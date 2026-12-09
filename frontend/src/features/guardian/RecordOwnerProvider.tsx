import { Fragment, useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { setPatientRecordNotFoundHandler } from '../../api/client'
import { guardianApi, type GuardianPatient } from '../../api/guardian'
import { createRecordApi, MY_RECORD_API } from '../../api/record'
import { patientRecordPaths } from '../../api/recordPaths'
import { messageOf } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { useToast } from '../../components/toast/ToastContext'
import { narrowedAccessMessage } from './access'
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

  // 보던 중 환자 기록 API가 404면 공개 범위가 줄었거나 해제됐을 수 있어 목록을 다시 받는다.
  useEffect(() => {
    if (!isGuardian) return
    setPatientRecordNotFoundHandler(reloadPatients)
    return () => setPatientRecordNotFoundHandler(null)
  }, [isGuardian, reloadPatients])

  useAccessChangeNotice(userId, patients, currentPatient)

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

/**
 * 다시 받은 환자 목록을 보고, 보던 환자가 바뀐 것을 한 곳에서 알린다. (G21)
 * - 보던 환자가 목록에서 빠짐(연결 해제): 안내 후 홈으로. 남은 환자가 없으면 RequireGuardianLink가 코드 입력 화면으로 보낸다.
 *   이미 홈이면 이동하지 않는다. (환자 선택 시트가 열려 있으면 그대로 둔다)
 * - 같은 환자의 공개 범위가 줄어듦: 안내만 한다. 볼 수 없게 된 화면에서 나가는 것은 RequireRecordPermission이 한다.
 * 보호자가 직접 다른 환자를 고른 경우와 범위가 넓어진 경우는 알리지 않는다.
 */
function useAccessChangeNotice(userId: number | null, patients: PatientsState | null, currentPatient: GuardianPatient | null) {
  const { showToast } = useToast()
  const navigate = useNavigate()
  const lastSeen = useRef<{ userId: number; patient: GuardianPatient } | null>(null)

  useEffect(() => {
    if (patients === null || userId === null) {
      lastSeen.current = null
      return
    }
    if (patients.status !== 'ready') return
    const prev = lastSeen.current?.userId === userId ? lastSeen.current.patient : null
    lastSeen.current = currentPatient ? { userId, patient: currentPatient } : null
    if (!prev) return

    const now = patients.patients.find((p) => p.patientId === prev.patientId)
    if (!now) {
      showToast(`${prev.nickname}님과의 연결이 해제됐어요`)
      if (window.location.pathname !== '/') navigate('/', { replace: true })
      return
    }
    if (now.patientId !== currentPatient?.patientId) return
    const message = narrowedAccessMessage(now.nickname, prev.access, now.access)
    if (message) showToast(message)
  }, [userId, patients, currentPatient, showToast, navigate])
}
