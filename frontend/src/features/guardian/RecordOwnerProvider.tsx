import { Fragment, useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { setPatientRecordNotFoundHandler } from '../../api/client'
import { guardianApi, type GuardianPatient } from '../../api/guardian'
import { createRecordApi, MY_RECORD_API } from '../../api/record'
import { patientRecordPaths } from '../../api/recordPaths'
import { messageOf } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { accessChangeNotice, type AccessChangeNotice } from './access'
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
 *
 * 보던 환자의 해제·공개 범위 축소는 환자 목록을 다시 받을 때 알아챈다. (환자 기록 API가 404일 때, 화면을 옮길 때, 앱으로 돌아올 때)
 * 알아채면 새 목록을 반영하지 않고 안내창을 띄우고, 확인을 누르면 새로고침한다. 주기적으로 확인하지는 않는다.
 * 보호자가 직접 다른 환자를 고르거나 해제한 경우(removePatient), 범위가 넓어진 경우는 알리지 않는다.
 */
export function RecordOwnerProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth()
  const userId = user?.id ?? null
  const isGuardian = user?.role === 'GUARDIAN'

  const [reloadKey, setReloadKey] = useState(0)
  // 누구의 목록인지 함께 저장해서, 다른 계정으로 다시 로그인했을 때 이전 목록을 쓰지 않는다.
  const [result, setResult] = useState<{ userId: number; value: PatientsResult } | null>(null)

  // 지금 보고 있는 환자. 다시 받은 목록과 비교해 해제·범위 축소를 알아챈다. (아래에서 렌더마다 맞춘다)
  const viewingRef = useRef<GuardianPatient | null>(null)
  // 보던 환자가 해제됐거나 범위가 줄었다는 안내창. 떠 있는 동안에는 새 목록을 반영하지 않고 화면을 그대로 둔다.
  const [notice, setNotice] = useState<AccessChangeNotice | null>(null)

  useEffect(() => {
    if (!isGuardian || userId === null) return
    let cancelled = false
    guardianApi
      .listPatients()
      .then((patients) => {
        if (cancelled) return
        const viewing = viewingRef.current
        const change = viewing ? accessChangeNotice(viewing, patients.find((p) => p.patientId === viewing.patientId)) : null
        if (change) setNotice((prev) => prev ?? change)
        else setResult({ userId, value: { status: 'ready', patients } })
      })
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
  useEffect(() => {
    viewingRef.current = currentPatient
  }, [currentPatient])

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

  const removePatient = useCallback(
    (patientId: number) => {
      if (userId === null) return
      // 보호자가 직접 해제한 환자는 안내창 없이 바로 뺀다.
      if (viewingRef.current?.patientId === patientId) viewingRef.current = null
      setResult((prev) => {
        if (prev?.userId !== userId || prev.value.status !== 'ready') return prev
        return { userId, value: { status: 'ready', patients: prev.value.patients.filter((p) => p.patientId !== patientId) } }
      })
    },
    [userId],
  )

  // 보던 중 환자 기록 API가 404면 공개 범위가 줄었거나 해제됐을 수 있어 목록을 다시 받는다.
  useEffect(() => {
    if (!isGuardian) return
    setPatientRecordNotFoundHandler(reloadPatients)
    return () => setPatientRecordNotFoundHandler(null)
  }, [isGuardian, reloadPatients])

  const value = useMemo<RecordOwnerContextValue>(
    () => ({ patients, currentPatient, selectPatient, reloadPatients, addConnectedPatient, removePatient, api }),
    [patients, currentPatient, selectPatient, reloadPatients, addConnectedPatient, removePatient, api],
  )

  return (
    <RecordOwnerContext.Provider value={value}>
      {/* 대상이 바뀌면 아래 화면을 새로 그린다. 화면마다 남아 있던 이전 사람의 기록·입력값이 섞이지 않게 한다. */}
      <Fragment key={currentPatientId === null ? 'me' : `patient-${currentPatientId}`}>{children}</Fragment>
      {/* 확인을 누르면 새로 시작한다. 해제면 홈으로(남은 환자가 없으면 코드 입력 화면), 범위 축소면 지금 화면을 새로고침
          (볼 수 없게 된 화면은 RequireRecordPermission이 홈·목록으로 보낸다). */}
      <ConfirmDialog
        open={notice !== null}
        title={notice?.title ?? ''}
        description={notice?.description}
        confirmLabel="확인"
        cancelLabel={null}
        confirmIcon={null}
        confirmVariant="primary"
        onConfirm={() => (notice?.kind === 'unlinked' ? window.location.assign('/') : window.location.reload())}
        onCancel={() => {}}
      />
    </RecordOwnerContext.Provider>
  )
}

