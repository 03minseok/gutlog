import { useState } from 'react'
import { myGuardianApi, type InviteCode } from '../../api/guardian'
import { ApiError, messageOf } from '../../api/types'
import { Button } from '../../components/Button'
import { FieldHint } from '../../components/FieldHint'
import { Icon } from '../../components/Icon'
import { useToast } from '../../components/toast/ToastContext'
import { formatRemaining } from './inviteCode'

interface InviteCodeSectionProps {
  /** 지금 유효한(또는 방금 만료된) 코드. 받은 적 없으면 null */
  inviteCode: InviteCode | null
  /** 만료까지 남은 초. 0이면 만료 */
  remaining: number | null
  onIssued: (code: InviteCode) => void
  /** 코드를 받으려는데 이미 보호자가 연결돼 있었다(409). 연결 상태를 다시 받는다. */
  onAlreadyLinked: () => void
}

/**
 * 보호자가 없을 때: 초대 코드 받기 · 코드와 남은 시간 · 복사 · 새 코드 받기.
 * 코드가 살아 있으면 복사가 주 버튼이고, 없거나 만료됐으면 코드 받기가 주 버튼이다.
 */
export function InviteCodeSection({ inviteCode, remaining, onIssued, onAlreadyLinked }: InviteCodeSectionProps) {
  const { showToast } = useToast()
  const [issuing, setIssuing] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const active = inviteCode !== null && remaining !== null && remaining > 0
  const expired = inviteCode !== null && !active

  async function issue() {
    if (issuing) return
    setIssuing(true)
    setError(null)
    try {
      onIssued(await myGuardianApi.issueInviteCode())
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) {
        showToast('이미 보호자와 연결돼 있어요')
        onAlreadyLinked()
      } else {
        setError(messageOf(err, '코드를 받지 못했어요. 다시 시도해 주세요.'))
      }
    } finally {
      setIssuing(false)
    }
  }

  async function copy() {
    if (!inviteCode) return
    setError(null)
    try {
      await navigator.clipboard.writeText(inviteCode.code)
      showToast('코드를 복사했어요')
    } catch {
      // 토스트는 완료 표시(체크 아이콘)라 실패는 카드 안에 오류로 보여준다.
      setError('복사하지 못했어요. 코드를 직접 알려 주세요.')
    }
  }

  const issueLabel = issuing ? '코드 받는 중…' : inviteCode ? '새 코드 받기' : '초대 코드 받기'

  return (
    <section aria-labelledby="invite-code-title" className="flex flex-col gap-3 rounded-card border border-gray-200 bg-white p-4">
      <div className="flex flex-col gap-1">
        <h2 id="invite-code-title" className="text-section font-bold">
          초대 코드
        </h2>
        <p className="text-body text-gray-700">보호자가 앱에서 이 코드를 입력하면 연결돼요. 코드는 10분 동안 한 번만 쓸 수 있어요.</p>
      </div>

      {inviteCode && (
        <div className="flex flex-col items-center gap-1.5 rounded-control bg-gray-100 px-4 pt-4 pb-3.5">
          <p
            aria-label={`초대 코드 ${inviteCode.code.split('').join(' ')}${expired ? ', 만료됨' : ''}`}
            className={`text-num font-bold tracking-widest tabular-nums ${expired ? 'text-gray-400 line-through' : 'text-ink'}`}
          >
            {inviteCode.code}
          </p>
          {active ? (
            <p className="flex items-center gap-1 text-label font-semibold text-gray-700 tabular-nums">
              <Icon name="schedule" size={16} />
              {formatRemaining(remaining)} 남음
            </p>
          ) : (
            <p className="text-label font-semibold text-gray-500">만료됐어요. 새 코드를 받아 주세요.</p>
          )}
        </div>
      )}

      {active ? (
        <>
          <Button onClick={copy} className="flex items-center justify-center gap-1.5">
            <Icon name="content_copy" size={20} />
            코드 복사
          </Button>
          <Button variant="outline" onClick={issue} disabled={issuing} className="w-full">
            {issueLabel}
          </Button>
          <FieldHint>새 코드를 받으면 지금 코드는 쓸 수 없어요</FieldHint>
        </>
      ) : (
        <Button onClick={issue} disabled={issuing}>
          {issueLabel}
        </Button>
      )}

      {error && <FieldHint tone="error">{error}</FieldHint>}
      <FieldHint>연결하면 처음에는 모든 기록이 비공개예요. 보여줄 기록은 연결한 뒤 직접 고를 수 있어요.</FieldHint>
    </section>
  )
}
