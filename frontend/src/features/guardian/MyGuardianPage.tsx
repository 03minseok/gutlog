import { useEffect, useState } from 'react'
import { Navigate, useNavigate } from 'react-router'
import { myGuardianApi, type InviteCode, type MyGuardian } from '../../api/guardian'
import { messageOf } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { FieldHint } from '../../components/FieldHint'
import { Icon } from '../../components/Icon'
import { useToast } from '../../components/toast/ToastContext'
import { ConnectedGuardianSection } from './ConnectedGuardianSection'
import { GuardianAccessSection } from './GuardianAccessSection'
import { InviteCodeSection } from './InviteCodeSection'
import { useRemainingSeconds } from './inviteCode'

type State =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'ready'; guardian: MyGuardian | null; inviteCode: InviteCode | null }

/** 코드를 보여주는 동안 보호자가 입력했는지 확인하는 간격 */
const POLL_INTERVAL_MS = 5000

/**
 * 보호자 연결 (/mypage/guardian, 환자만). 하단 탭 있음, gray-50 바탕.
 * - 보호자가 없으면 초대 코드를 받아 보여주고, 코드가 살아 있는 동안 5초마다 연결됐는지 확인한다.
 *   화면이 가려져 있으면(다른 탭) 확인하지 않는다. 연결되면 바로 "연결된 보호자"로 바뀐다.
 * - 보호자가 있으면 닉네임·연결한 날·연결 해제, 그 아래 기록 종류별 공개 범위(저장 버튼으로 반영).
 *   이번 연결에서 처음 공개할 때는 건강정보 공개 동의 시트를 먼저 띄운다.
 */
export function MyGuardianPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const { showToast } = useToast()
  const [state, setState] = useState<State>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let cancelled = false
    Promise.all([myGuardianApi.get(), myGuardianApi.getInviteCode()])
      .then(([guardian, inviteCode]) => !cancelled && setState({ status: 'ready', guardian, inviteCode: guardian ? null : inviteCode }))
      .catch((err) => !cancelled && setState({ status: 'error', message: messageOf(err, '보호자 연결 정보를 불러오지 못했어요') }))
    return () => {
      cancelled = true
    }
  }, [reloadKey])

  /** 연결된 보호자 정보 일부만 바꾼다 (공개 범위 저장, 동의 기록) */
  function patchGuardian(patch: Partial<MyGuardian>) {
    setState((prev) => (prev.status === 'ready' && prev.guardian ? { ...prev, guardian: { ...prev.guardian, ...patch } } : prev))
  }

  function reload() {
    setState({ status: 'loading' })
    setReloadKey((k) => k + 1)
  }

  const inviteCode = state.status === 'ready' ? state.inviteCode : null
  const remaining = useRemainingSeconds(inviteCode?.expiresAt ?? null)
  const waiting = state.status === 'ready' && state.guardian === null && remaining !== null && remaining > 0

  useEffect(() => {
    if (!waiting) return
    let cancelled = false
    const timer = setInterval(() => {
      if (document.hidden) return
      myGuardianApi
        .get()
        .then((guardian) => {
          if (cancelled || !guardian) return
          setState({ status: 'ready', guardian, inviteCode: null })
          showToast(`${guardian.guardianNickname}님과 연결됐어요`)
        })
        .catch(() => {
          // 다음 확인 때 다시 시도한다. (401은 인터셉터가 처리한다)
        })
    }, POLL_INTERVAL_MS)
    return () => {
      cancelled = true
      clearInterval(timer)
    }
  }, [waiting, showToast])

  // 보호자 연결 API는 환자만 쓸 수 있다. (화면 흐름용이며 실제 검사는 백엔드가 404로 한다)
  if (user && user.role !== 'PATIENT') return <Navigate to="/mypage" replace />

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
        <h1 className="text-section font-bold">보호자 연결</h1>
      </header>

      <div className="flex flex-col gap-4 px-4 pt-1 pb-6">
        {state.status === 'loading' && (
          <div role="status" aria-label="불러오는 중" className="flex flex-col gap-3 rounded-card border border-gray-200 bg-white p-4">
            <span className="h-5 w-24 animate-pulse rounded-control bg-gray-100" />
            <span className="h-20 animate-pulse rounded-control bg-gray-100" />
            <span className="h-12 animate-pulse rounded-control bg-gray-100" />
          </div>
        )}

        {state.status === 'error' && (
          <div className="flex min-h-14 items-center justify-between gap-2 rounded-card border border-error-border bg-error-bg py-1.5 pr-1.5 pl-4">
            <FieldHint tone="error">{state.message}</FieldHint>
            <button
              type="button"
              onClick={reload}
              className="flex h-11 flex-none items-center gap-1 rounded-control px-3 text-label font-semibold text-ink hover:bg-white/70"
            >
              <Icon name="refresh" size={18} />
              다시 시도
            </button>
          </div>
        )}

        {state.status === 'ready' &&
          (state.guardian ? (
            <>
              <ConnectedGuardianSection guardian={state.guardian} onDisconnected={reload} />
              <GuardianAccessSection
                access={state.guardian.access}
                guardianNickname={state.guardian.guardianNickname}
                consent={state.guardian.consent}
                onSaved={(access) => patchGuardian({ access })}
                onConsentChange={(consent) => patchGuardian({ consent })}
                onLinkGone={reload}
              />
            </>
          ) : (
            <InviteCodeSection
              inviteCode={state.inviteCode}
              remaining={remaining}
              onIssued={(code) => setState({ status: 'ready', guardian: null, inviteCode: code })}
              onAlreadyLinked={reload}
            />
          ))}
      </div>
    </div>
  )
}
