import { createContext, useContext } from 'react'
import type { GuardianPatient, GuardianRecordType } from '../../api/guardian'
import type { RecordApi } from '../../api/record'
import { permissionOf, type RecordPermission } from './access'

/** 보호자의 연결된 환자 목록 상태 */
export type PatientsState =
  | { status: 'loading' }
  | { status: 'ready'; patients: GuardianPatient[] }
  | { status: 'error'; message: string }

export interface RecordOwnerContextValue {
  /** 보호자일 때 연결된 환자 목록. 보호자가 아니면(또는 내 정보를 받기 전에는) null */
  patients: PatientsState | null
  /**
   * 지금 보고 있는 환자. 내 기록을 볼 때는 null이다.
   * 보호자가 고른 환자가 목록에 없으면(해제된 경우) 첫 번째 환자다.
   */
  currentPatient: GuardianPatient | null
  /** 볼 환자를 바꾼다. 화면이 새로 그려지고 모든 데이터를 그 환자 것으로 다시 받는다. */
  selectPatient: (patientId: number) => void
  /** 환자 목록을 다시 받는다. (연결·해제 뒤) 받는 동안에는 이전 목록을 그대로 둔다. */
  reloadPatients: () => void
  /** 코드 입력으로 방금 연결한 환자를 목록에 넣고 그 환자를 본다. (목록을 다시 받기 전에 홈으로 가도 막히지 않게) */
  addConnectedPatient: (patient: GuardianPatient) => void
  /** 보호자가 직접 해제한 환자를 목록에서 바로 뺀다. (안내창 없이) */
  removePatient: (patientId: number) => void
  /** 지금 대상(나 또는 보고 있는 환자)의 기록 API. 대상이 같으면 같은 객체다. */
  api: RecordApi
}

export const RecordOwnerContext = createContext<RecordOwnerContextValue | null>(null)

export function useRecordOwner(): RecordOwnerContextValue {
  const value = useContext(RecordOwnerContext)
  if (!value) throw new Error('useRecordOwner는 RecordOwnerProvider 안에서만 사용할 수 있어요.')
  return value
}

/** 기록 화면이 쓰는 API. 내 기록과 환자 기록을 같은 모양으로 부른다. */
export function useRecordApi(): RecordApi {
  return useRecordOwner().api
}

/**
 * 보호자가 환자 대신 기록할 때 누구의 기록인지 보여주는 데 쓴다. (입력 화면 띠, 저장·삭제 토스트)
 * - name: 보고 있는 환자의 닉네임. 내 기록이면 null
 * - prefix: 토스트 앞에 붙일 "{환자}님의 ". 내 기록이면 빈 문자열
 */
export function useRecordOwnerName(): { name: string | null; prefix: string } {
  const name = useRecordOwner().currentPatient?.nickname ?? null
  return { name, prefix: name ? `${name}님의 ` : '' }
}

/**
 * 기록 종류별로 지금 할 수 있는 것. 내 기록이면 모두 되고, 보호자는 보고 있는 환자의 공개 범위를 따른다.
 * 화면 흐름용이며 실제 검사는 백엔드가 404로 한다.
 */
export function useRecordPermission(): (type: GuardianRecordType) => RecordPermission {
  const access = useRecordOwner().currentPatient?.access ?? null
  return (type) => permissionOf(access, type)
}
