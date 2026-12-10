import { api, unwrap } from './client'
import type { ApiResponse } from './types'

/** 기록 종류별 공개 범위. 백엔드 enum GuardianAccess와 같은 값. EDIT는 VIEW의 조회도 할 수 있다. */
export type AccessLevel = 'PRIVATE' | 'VIEW' | 'EDIT'

/** 공개 범위 5종. 연결·재연결하면 전부 PRIVATE로 시작한다. */
export interface GuardianAccess {
  meal: AccessLevel
  bowel: AccessLevel
  medication: AccessLevel
  weight: AccessLevel
  sleep: AccessLevel
}

/** 기록 종류 이름 (공개 범위의 키) */
export type GuardianRecordType = keyof GuardianAccess

/** 환자에게 보이는 연결된 보호자. 보호자 정보는 닉네임만 보인다. */
export interface MyGuardian {
  guardianNickname: string
  /** 'yyyy-MM-ddTHH:mm:ss' */
  connectedAt: string
  access: GuardianAccess
  /** 이번 연결에서 한 건강정보 공개 동의. 아직 없으면 null (재연결하면 다시 null) */
  consent: GuardianConsent | null
}

/**
 * 건강정보 공개 동의 문서 버전. 서버 GuardianShareConsent.CURRENT_DOCUMENT_VERSION, docs/guardian/consent.md와 같아야 한다.
 * 문구를 바꾸면 세 곳을 함께 바꾼다.
 */
export const CONSENT_DOCUMENT_VERSION = '2026-12-10'

/** 환자가 동의한 문서 버전과 시각 */
export interface GuardianConsent {
  documentVersion: string
  /** 'yyyy-MM-ddTHH:mm:ss' */
  consentedAt: string
}

/** 초대 코드. 영문 대문자와 숫자 6자리, 10분 유효, 1회용 */
export interface InviteCode {
  code: string
  /** 'yyyy-MM-ddTHH:mm:ss'. 이 시각과 같거나 지나면 만료다. */
  expiresAt: string
}

/** 보호자에게 보이는 연결된 환자. 환자 정보는 닉네임만 보인다. */
export interface GuardianPatient {
  patientId: number
  nickname: string
  /** 'yyyy-MM-ddTHH:mm:ss' */
  connectedAt: string
  access: GuardianAccess
}

/** /api/my-guardian — 환자 쪽. PATIENT가 아니면 모두 404 */
export const myGuardianApi = {
  /** 연결된 보호자. 연결이 없으면 null */
  get: () => unwrap(api.get<ApiResponse<MyGuardian | null>>('/my-guardian')),

  /** 보호자 연결 해제. 연결이 없으면 404 */
  disconnect: () => unwrap(api.delete<ApiResponse<null>>('/my-guardian')),

  /** 지금 유효한 초대 코드. 없으면 null */
  getInviteCode: () => unwrap(api.get<ApiResponse<InviteCode | null>>('/my-guardian/invite-code')),

  /** 발급·재발급 (재발급하면 이전 코드는 못 쓴다). 이미 보호자가 연결돼 있으면 409 */
  issueInviteCode: () => unwrap(api.post<ApiResponse<InviteCode>>('/my-guardian/invite-code')),

  /**
   * 건강정보 공개 동의. 이번 연결에 같은 버전 동의가 있으면 새로 만들지 않고 그것을 돌려준다.
   * 문서 버전이 서버와 다르면 400, 연결이 없으면 404
   */
  agreeConsent: () =>
    unwrap(api.post<ApiResponse<GuardianConsent>>('/my-guardian/consent', { documentVersion: CONSENT_DOCUMENT_VERSION })),

  /** 공개 범위 변경. 5종 모두 보내는 전체 교체. 연결이 없으면 404, 하나라도 여는데 동의가 없으면 409 */
  updateAccess: (access: GuardianAccess) => unwrap(api.put<ApiResponse<GuardianAccess>>('/my-guardian/access', access)),
}

/** /api/guardian/patients — 보호자 쪽. GUARDIAN이 아니면 모두 404 */
export const guardianApi = {
  /**
   * 초대 코드로 환자와 연결. 서버가 앞뒤 공백을 지우고 대문자로 바꿔 검사한다.
   * 형식 오류 400, 없는·만료된·사용된 코드 404, 환자 2명 초과·이미 연결된 환자 409, 3번 틀리면 1분 동안 429
   */
  connect: (code: string) => unwrap(api.post<ApiResponse<GuardianPatient>>('/guardian/patients', { code })),

  /** 연결된 환자 목록 (먼저 연결한 순) */
  listPatients: () => unwrap(api.get<ApiResponse<GuardianPatient[]>>('/guardian/patients')),

  /** 연결 해제. 연결이 없으면 404 */
  disconnect: (patientId: number) => unwrap(api.delete<ApiResponse<null>>(`/guardian/patients/${patientId}`)),
}
