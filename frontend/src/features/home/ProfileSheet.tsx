import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { myGuardianApi, type MyGuardian } from '../../api/guardian'
import { useAuth } from '../../auth/AuthContext'
import { BottomSheet } from '../../components/BottomSheet'
import { Icon } from '../../components/Icon'
import { GUARDIAN_CONNECT_PATH, MY_GUARDIAN_PATH } from '../guardian/paths'
import { useRecordOwner } from '../guardian/RecordOwnerContext'
import { IBD_TYPE_OPTIONS, ROLE_OPTIONS } from '../user/constants'

/** 보호자당 연결할 수 있는 환자 수 */
const MAX_PATIENTS = 2

/** 홈 왼쪽 위 프로필 네모를 누르면 여는 시트. 보호자는 환자 선택, 그 외는 내 정보. */
export function ProfileSheet({ onClose }: { onClose: () => void }) {
  const { user } = useAuth()
  return user?.role === 'GUARDIAN' ? <PatientSelectSheet onClose={onClose} /> : <MyInfoSheet onClose={onClose} />
}

/**
 * 보호자: 연결된 환자 목록. 누르면 그 환자로 바뀌고(홈이 새로 그려진다) 시트가 닫힌다.
 * 열 때 목록을 다시 받아 해제된 환자를 뺀다. 2명 미만이면 "환자 추가"로 코드 입력 화면에 간다.
 */
function PatientSelectSheet({ onClose }: { onClose: () => void }) {
  const navigate = useNavigate()
  const { user } = useAuth()
  const { patients, currentPatient, selectPatient, reloadPatients } = useRecordOwner()
  const list = patients?.status === 'ready' ? patients.patients : []

  useEffect(() => {
    reloadPatients()
  }, [reloadPatients])

  function choose(patientId: number) {
    onClose()
    if (patientId !== currentPatient?.patientId) selectPatient(patientId)
  }

  return (
    <BottomSheet title="환자 선택" onClose={onClose}>
      <div className="flex flex-col gap-3">
        <ul className="flex flex-col gap-2">
          {list.map((patient) => {
            const current = patient.patientId === currentPatient?.patientId
            return (
              <li key={patient.patientId}>
                <button
                  type="button"
                  onClick={() => choose(patient.patientId)}
                  aria-current={current || undefined}
                  className={
                    'flex min-h-14 w-full items-center gap-3 rounded-card border bg-white py-2 pr-3 pl-3 text-left ' +
                    (current ? 'border-sky-700' : 'border-gray-200 hover:border-gray-300')
                  }
                >
                  <Initial name={patient.nickname} />
                  <span className="flex min-w-0 flex-1 flex-col">
                    <span className="truncate text-body font-semibold">{patient.nickname}</span>
                    {current && <span className="text-label text-sky-700">보고 있는 환자</span>}
                  </span>
                  {current && <Icon name="check_circle" size={22} filled className="flex-none text-sky-700" />}
                </button>
              </li>
            )
          })}
        </ul>
        {list.length < MAX_PATIENTS && (
          <button
            type="button"
            onClick={() => {
              onClose()
              navigate(GUARDIAN_CONNECT_PATH)
            }}
            className="flex min-h-12 items-center justify-center gap-1.5 rounded-card border border-dashed border-gray-300 text-body font-semibold text-sky-700 hover:bg-sky-50"
          >
            <Icon name="add" size={20} />
            환자 추가
          </button>
        )}
        <p className="px-1 text-label text-gray-500">
          {user?.nickname}님은 환자를 {MAX_PATIENTS}명까지 연결할 수 있어요. 환자가 공개한 기록만 보여요.
        </p>
      </div>
    </BottomSheet>
  )
}

/** 환자·기타: 내 정보 요약. 환자는 연결된 보호자도 보여준다. */
function MyInfoSheet({ onClose }: { onClose: () => void }) {
  const { user } = useAuth()
  const isPatient = user?.role === 'PATIENT'
  const roleLabel = ROLE_OPTIONS.find((r) => r.value === user?.role)?.label
  const ibdLabel = IBD_TYPE_OPTIONS.find((t) => t.value === user?.ibdType)?.label
  // undefined: 받는 중, null: 연결 없음
  const [guardian, setGuardian] = useState<MyGuardian | null | undefined>(undefined)
  const [guardianFailed, setGuardianFailed] = useState(false)

  useEffect(() => {
    if (!isPatient) return
    let cancelled = false
    myGuardianApi
      .get()
      .then((g) => !cancelled && setGuardian(g))
      .catch(() => !cancelled && setGuardianFailed(true))
    return () => {
      cancelled = true
    }
  }, [isPatient])

  const guardianText = guardianFailed ? '불러오지 못함' : guardian === undefined ? '불러오는 중…' : guardian === null ? '없음' : guardian.guardianNickname

  return (
    <BottomSheet title="내 정보" onClose={onClose}>
      <div className="flex flex-col gap-3">
        {user && (
          <section className="flex items-center gap-3 rounded-card border border-gray-200 bg-white p-4">
            <Initial name={user.nickname} />
            <div className="flex min-w-0 flex-col">
              <p className="truncate text-section font-bold">{user.nickname}</p>
              <p className="text-label font-medium text-gray-500">
                {user.username} · {roleLabel}
                {ibdLabel && ` · ${ibdLabel}`}
              </p>
            </div>
          </section>
        )}
        {isPatient && (
          <SheetLink to={MY_GUARDIAN_PATH} icon="supervisor_account" label="보호자" value={guardianText} onNavigate={onClose} />
        )}
        <SheetLink to="/mypage" icon="person" label="마이페이지" onNavigate={onClose} />
      </div>
    </BottomSheet>
  )
}

function SheetLink({ to, icon, label, value, onNavigate }: { to: string; icon: string; label: string; value?: string; onNavigate: () => void }) {
  return (
    <Link
      to={to}
      onClick={onNavigate}
      className="flex min-h-12 items-center gap-3 rounded-card border border-gray-200 bg-white px-4 py-3 hover:border-gray-300"
    >
      <Icon name={icon} size={22} className="text-gray-700" />
      <span className="flex-1 text-body font-semibold">{label}</span>
      {value && <span className="text-label text-gray-500">{value}</span>}
      <Icon name="chevron_right" className="text-gray-400" />
    </Link>
  )
}

/** 이름 첫 글자를 넣은 40px 둥근 네모 (홈 프로필 네모와 같은 모양) */
export function Initial({ name }: { name: string }) {
  return (
    <span aria-hidden="true" className="flex h-10 w-10 flex-none items-center justify-center rounded-tile bg-sky-100 text-section font-bold text-sky-800">
      {name.slice(0, 1)}
    </span>
  )
}
