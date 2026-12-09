import { Fragment, useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { guardianApi, type GuardianPatient } from '../../api/guardian'
import { createRecordApi, MY_RECORD_API } from '../../api/record'
import { patientRecordPaths } from '../../api/recordPaths'
import { messageOf } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { currentPatientStorage } from './currentPatientStorage'
import { RecordOwnerContext, type PatientsState, type RecordOwnerContextValue } from './RecordOwnerContext'

type PatientsResult = Exclude<PatientsState, { status: 'loading' }>

const LOADING: PatientsState = { status: 'loading' }

/**
 * 기록 화면이 누구의 기록을 볼지 정한다.
 * - 환자·기타 계정: 내 기록 (/api/record/**, /api/my-medicines)
 * - 보호자 계정: 연결된 환자 중 고른 환자의 기록 (/api/guardian/patients/{id}/**)
 * 보호자가 환자를 고르기 전(목록을 받는 중, 연결 없음)에는 내 기록 API를 그대로 둔다.
 * 보호자의 자기 기록 API는 404이므로, 그동안 기록 화면은 RequireGuardianLink가 막는다.
 */
export function RecordOwnerProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth()
  const userId = user?.id ?? null
  const isGuardian = user?.role === 'GUARDIAN'

  const [reloadKey, setReloadKey] = useState(0)
  // 누구의 목록인지 함께 저장해서, 다른 계정으로 다시 로그인했을 때 이전 목록을 쓰지 않는다.
  const [result, setResult] = useState<{ userId: number; value: PatientsResult } | null>(null)

  useEffect(() => {
    if (!isGuardian || userId === null) return
    let cancelled = false
    guardianApi
      .listPatients()
      .then((patients) => !cancelled && setResult({ userId, value: { status: 'ready', patients } }))
      .catch(
        (err) =>
          !cancelled && setResult({ userId, value: { status: 'error', message: messageOf(err, '연결된 환자를 불러오지 못했어요') } }),
      )
    return () => {
      cancelled = true
    }
  }, [isGuardian, userId, reloadKey])

  const patients: PatientsState | null = !isGuardian
    ? null
    : result !== null && result.userId === userId
      ? result.value
      : LOADING

  const [selectedId, setSelectedId] = useState<number | null>(currentPatientStorage.get)
  const patientList = patients?.status === 'ready' ? patients.patients : []
  const currentPatient = patientList.find((p) => p.patientId === selectedId) ?? patientList[0] ?? null
  const currentPatientId = currentPatient?.patientId ?? null

  // 대상이 같으면 같은 객체를 돌려줘서, 이 API를 의존성으로 쓰는 화면이 다시 요청하지 않게 한다.
  const api = useMemo(
    () => (currentPatientId === null ? MY_RECORD_API : createRecordApi(patientRecordPaths(currentPatientId))),
    [currentPatientId],
  )

  const selectPatient = useCallback((patientId: number) => {
    currentPatientStorage.set(patientId)
    setSelectedId(patientId)
  }, [])

  const reloadPatients = useCallback(() => setReloadKey((k) => k + 1), [])

  const addConnectedPatient = useCallback(
    (patient: GuardianPatient) => {
      if (userId === null) return
      setResult((prev) => {
        const before = prev?.userId === userId && prev.value.status === 'ready' ? prev.value.patients : []
        const patients = [...before.filter((p) => p.patientId !== patient.patientId), patient]
        return { userId, value: { status: 'ready', patients } }
      })
      selectPatient(patient.patientId)
    },
    [userId, selectPatient],
  )

  const value = useMemo<RecordOwnerContextValue>(
    () => ({ patients, currentPatient, selectPatient, reloadPatients, addConnectedPatient, api }),
    [patients, currentPatient, selectPatient, reloadPatients, addConnectedPatient, api],
  )

  return (
    <RecordOwnerContext.Provider value={value}>
      {/* 대상이 바뀌면 아래 화면을 새로 그린다. 화면마다 남아 있던 이전 사람의 기록·입력값이 섞이지 않게 한다. */}
      <Fragment key={currentPatientId === null ? 'me' : `patient-${currentPatientId}`}>{children}</Fragment>
    </RecordOwnerContext.Provider>
  )
}
