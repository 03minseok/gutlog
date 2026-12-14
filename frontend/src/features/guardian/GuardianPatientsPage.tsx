import { useEffect, useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import { guardianApi, type GuardianPatient } from '../../api/guardian'
import { isNotFound, messageOf } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { Button } from '../../components/Button'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { FieldHint } from '../../components/FieldHint'
import { Icon } from '../../components/Icon'
import { useToast } from '../../components/toast/ToastContext'
import { formatDateLabel, splitDateTime } from '../../lib/date'
import { Initial } from '../home/ProfileSheet'
import { ACCESS_LEVEL_OPTIONS, ACCESS_RECORD_TYPES } from './access'
import { GUARDIAN_CONNECT_PATH, MAX_PATIENTS } from './paths'
import { useRecordOwner } from './RecordOwnerContext'

/**
 * 연결된 환자 (/mypage/patients, 보호자만, G27). 환자의 "보호자 연결" 화면과 짝이다.
 * 환자마다 닉네임 · 연결한 날 · 공개한 기록 · 확인창을 거친 연결 해제. 2명 미만이면 "환자 추가".
 * 들어올 때 목록을 다시 받는다. 해제하면 목록에서 바로 빼고(removePatient), 남은 환자가 없으면
 * RequireGuardianLink가 초대 코드 입력 화면으로 보낸다.
 */
export function GuardianPatientsPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const { patients, currentPatient, reloadPatients } = useRecordOwner()
  const list = patients?.status === 'ready' ? patients.patients : []

  useEffect(() => {
    reloadPatients()
  }, [reloadPatients])

  // 보호자 연결 API는 보호자만 쓸 수 있다. (화면 흐름용이며 실제 검사는 백엔드가 404로 한다)
  if (user && user.role !== 'GUARDIAN') return <Navigate to="/mypage" replace />

  return (
    <div className="flex flex-col">
      <header className="flex h-13 items-center gap-1 px-1.5">
        <button
          type="button"
          onClick={() => navigate('/mypage')}
          aria-label="마이페이지로 돌아가기"
          className="flex h-11 w-11 items-center justify-center rounded-control text-ink hover:bg-gray-100"
        >
          <Icon name="arrow_back_ios_new" size={20} />
        </button>
        <h1 className="text-section font-bold">연결된 환자</h1>
      </header>

      <div className="flex flex-col gap-3 px-4 pt-1 pb-6">
        <ul className="flex flex-col gap-3">
          {list.map((patient) => (
            <li key={patient.patientId}>
              <PatientCard patient={patient} current={patient.patientId === currentPatient?.patientId} />
            </li>
          ))}
        </ul>
        {list.length < MAX_PATIENTS && (
          <Link
            to={GUARDIAN_CONNECT_PATH}
            className="flex min-h-12 items-center justify-center gap-1.5 rounded-card border border-dashed border-gray-300 text-body font-semibold text-sky-700 hover:bg-sky-50"
          >
            <Icon name="add" size={20} />
            환자 추가
          </Link>
        )}
        <p className="px-1 text-label text-gray-500">환자를 {MAX_PATIENTS}명까지 연결할 수 있어요. 공개 범위는 환자가 정해요.</p>
      </div>
    </div>
  )
}

/** 공개한 종류만 "식사 보기만 · 배변 수정 가능"으로. 모두 비공개면 null */
function sharedSummary(patient: GuardianPatient): string | null {
  const shared = ACCESS_RECORD_TYPES.filter(({ type }) => patient.access[type] !== 'PRIVATE').map(
    ({ type, label }) => `${label} ${ACCESS_LEVEL_OPTIONS.find((o) => o.value === patient.access[type])?.label}`,
  )
  return shared.length > 0 ? shared.join(' · ') : null
}

/**
 * 환자 한 명: 첫 글자 네모 + 닉네임 15/700(보고 있는 환자면 옆에 "보고 있는 환자" 13 sky-700) + "12월 9일 수요일에 연결" 13 gray-500
 * → 공개한 기록 한 줄 → "연결 해제" outline + link_off → 확인창.
 */
function PatientCard({ patient, current }: { patient: GuardianPatient; current: boolean }) {
  const { showToast } = useToast()
  const { removePatient } = useRecordOwner()
  const [confirming, setConfirming] = useState(false)
  const [disconnecting, setDisconnecting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const summary = sharedSummary(patient)

  async function disconnect() {
    if (disconnecting) return
    setDisconnecting(true)
    setError(null)
    try {
      await guardianApi.disconnect(patient.patientId)
      showToast(`${patient.nickname}님과 연결을 해제했어요`)
      removePatient(patient.patientId)
    } catch (err) {
      if (isNotFound(err)) {
        // 환자 쪽에서 먼저 해제했다.
        showToast('이미 연결이 해제됐어요')
        removePatient(patient.patientId)
      } else {
        setConfirming(false)
        setError(messageOf(err, '연결을 해제하지 못했어요. 다시 시도해 주세요.'))
        setDisconnecting(false)
      }
    }
  }

  return (
    <section aria-label={patient.nickname} className="flex flex-col gap-3 rounded-card border border-gray-200 bg-white p-4">
      <div className="flex items-center gap-3">
        <Initial name={patient.nickname} />
        <div className="flex min-w-0 flex-col">
          <p className="flex min-w-0 items-baseline gap-1.5">
            <span className="truncate text-body font-bold">{patient.nickname}</span>
            {current && <span className="flex-none text-label text-sky-700">보고 있는 환자</span>}
          </p>
          <p className="text-label text-gray-500">{formatDateLabel(splitDateTime(patient.connectedAt).date)}에 연결</p>
        </div>
      </div>
      <p className="text-label text-gray-700">
        <span className="font-semibold">공개한 기록</span> <span className="text-gray-500">{summary ?? '아직 없어요'}</span>
      </p>
      <Button variant="outline" onClick={() => setConfirming(true)} className="flex w-full items-center justify-center gap-1.5">
        <Icon name="link_off" size={20} />
        연결 해제
      </Button>
      {error && <FieldHint tone="error">{error}</FieldHint>}

      <ConfirmDialog
        open={confirming}
        title={`${patient.nickname}님과 연결을 해제할까요?`}
        description={`해제하면 ${patient.nickname}님의 기록을 더 볼 수 없어요. 다시 연결하려면 ${patient.nickname}님에게 새 초대 코드를 받아야 해요.`}
        confirmLabel="연결 해제"
        confirmIcon="link_off"
        pending={disconnecting}
        onConfirm={disconnect}
        onCancel={() => setConfirming(false)}
      />
    </section>
  )
}
