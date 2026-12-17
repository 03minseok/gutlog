import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import { guardianApi } from '../../api/guardian'
import { messageOf } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { Button } from '../../components/Button'
import { FieldHint } from '../../components/FieldHint'
import { FullScreenStatus } from '../../components/FullScreenStatus'
import { Icon } from '../../components/Icon'
import { Field } from '../../components/Field'
import { InputBox } from '../../components/InputBox'
import { NoticeBox } from '../../components/NoticeBox'
import { useToast } from '../../components/toast/ToastContext'
import { COMMUNITY_PATH } from '../community/constants'
import { useRecordOwner } from './RecordOwnerContext'

const CODE_LENGTH = 6

/** 입력값을 서버 형식(영문 대문자·숫자 6자리)에 맞춘다. 서버도 공백을 지우고 대문자로 바꿔 검사한다. (C2) */
function normalizeCode(value: string): string {
  return value
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, '')
    .slice(0, CODE_LENGTH)
}

/**
 * 보호자의 초대 코드 입력 (/guardian/connect, 보호자만). 하단 탭 없음, 흰 바탕. 로그인 화면과 같은 짜임.
 * 연결된 환자가 없는 보호자는 RequireGuardianLink가 어디로 가든 여기로 보낸다.
 * 연결하면 그 환자를 보고 있는 환자로 정하고 홈으로 간다.
 * 실패 문구는 서버 것을 그대로 보여준다: 없는·만료된 코드 404, 환자 2명 초과·이미 연결된 환자 409, 3번 틀리면 1분 동안 429.
 */
export function GuardianConnectPage() {
  const { user, userLoadFailed, retryUser, logout } = useAuth()
  const { patients, addConnectedPatient } = useRecordOwner()
  const navigate = useNavigate()
  const { showToast } = useToast()
  const [code, setCode] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  if (!user) {
    return <FullScreenStatus error={userLoadFailed ? '내 정보를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.' : null} onRetry={retryUser} />
  }
  if (user.role !== 'GUARDIAN') return <Navigate to="/" replace />

  // 이미 환자가 있는 보호자가 주소로 들어온 경우 (2번째 환자 추가 진입점은 G20에서 만든다)
  const hasPatient = patients?.status === 'ready' && patients.patients.length > 0
  const complete = code.length === CODE_LENGTH

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    if (!complete || submitting) return
    setSubmitting(true)
    setError(null)
    try {
      const patient = await guardianApi.connect(code)
      addConnectedPatient(patient)
      showToast(`${patient.nickname}님과 연결됐어요`)
      navigate('/', { replace: true })
    } catch (err) {
      setError(messageOf(err, '연결하지 못했어요. 다시 시도해 주세요.'))
      setSubmitting(false)
    }
  }

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-9 overflow-y-auto px-5 pt-16 pb-[max(24px,env(safe-area-inset-bottom))]">
      {hasPatient && (
        <button
          type="button"
          onClick={() => navigate('/')}
          aria-label="홈으로 돌아가기"
          className="-mt-12 -ml-3 flex h-11 w-11 items-center justify-center rounded-control text-ink hover:bg-gray-100"
        >
          <Icon name="arrow_back_ios_new" size={20} />
        </button>
      )}
      <div className="flex flex-col gap-4">
        <div aria-hidden="true" className="flex h-12 w-12 items-center justify-center rounded-control bg-sky-100 text-sky-700">
          <Icon name="supervisor_account" size={26} />
        </div>
        <div className="flex flex-col gap-1">
          <h1 className="text-title font-bold tracking-[-0.015em]">환자와 연결하기</h1>
          <p className="text-body text-gray-500">
            {user.nickname}님, 환자의 마이페이지 "보호자 연결"에서 받은 초대 코드 6자리를 입력해 주세요.
          </p>
        </div>
      </div>

      <form onSubmit={handleSubmit} className="flex flex-col gap-3" noValidate>
        <Field label="초대 코드">
          <InputBox
          value={code}
          onChange={(e) => {
            setCode(normalizeCode(e.target.value))
            setError(null)
          }}
          invalid={error !== null}
          placeholder="예: A1B2C3"
          autoComplete="one-time-code"
          autoCapitalize="characters"
          autoCorrect="off"
          spellCheck={false}
          inputClassName="font-semibold tracking-widest tabular-nums"
          />
        </Field>
        {error && <NoticeBox>{error}</NoticeBox>}
        <Button type="submit" disabled={!complete || submitting} className="mt-2">
          {submitting ? '연결하는 중…' : complete ? '연결하기' : `코드 ${CODE_LENGTH}자리를 입력하세요`}
        </Button>
        <FieldHint>코드는 환자가 받은 뒤 10분 동안 쓸 수 있어요. 3번 틀리면 1분 동안 입력할 수 없어요.</FieldHint>
      </form>

      {/* 연결 전에도 커뮤니티는 쓸 수 있다(Q6). 이 화면에는 하단 탭이 없어서 들어가는 길을 둔다. */}
      <div className="mt-auto flex flex-col items-center">
        <Link
          to={COMMUNITY_PATH}
          className="flex h-11 items-center gap-1 rounded-control px-3 text-body font-semibold text-sky-700 hover:text-sky-800 focus-ring"
        >
          <Icon name="forum" size={18} />
          커뮤니티 둘러보기
        </Link>
        <button type="button" onClick={logout} className="h-11 rounded-control px-3 text-body font-semibold text-gray-500 hover:text-ink">
          로그아웃
        </button>
      </div>
    </div>
  )
}
