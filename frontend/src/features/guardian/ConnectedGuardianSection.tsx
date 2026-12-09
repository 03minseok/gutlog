import { useState } from 'react'
import { myGuardianApi, type MyGuardian } from '../../api/guardian'
import { isNotFound, messageOf } from '../../api/types'
import { Button } from '../../components/Button'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { FieldHint } from '../../components/FieldHint'
import { Icon } from '../../components/Icon'
import { useToast } from '../../components/toast/ToastContext'
import { formatDateLabel, splitDateTime } from '../../lib/date'

interface ConnectedGuardianSectionProps {
  guardian: MyGuardian
  /** 해제했거나, 이미 해제돼 있었다(404). 연결 상태를 다시 받는다. */
  onDisconnected: () => void
}

/** 보호자가 연결돼 있을 때: 보호자 닉네임 · 연결한 날 · 연결 해제(확인창). 공개 범위는 아래 GuardianAccessSection이 맡는다. */
export function ConnectedGuardianSection({ guardian, onDisconnected }: ConnectedGuardianSectionProps) {
  const { showToast } = useToast()
  const [confirming, setConfirming] = useState(false)
  const [disconnecting, setDisconnecting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function disconnect() {
    if (disconnecting) return
    setDisconnecting(true)
    setError(null)
    try {
      await myGuardianApi.disconnect()
      showToast('보호자 연결을 해제했어요')
      onDisconnected()
    } catch (err) {
      if (isNotFound(err)) {
        // 보호자 쪽에서 먼저 해제했다.
        showToast('이미 연결이 해제됐어요')
        onDisconnected()
      } else {
        setConfirming(false)
        setError(messageOf(err, '연결을 해제하지 못했어요. 다시 시도해 주세요.'))
      }
    } finally {
      setDisconnecting(false)
    }
  }

  return (
    <section aria-labelledby="my-guardian-title" className="flex flex-col gap-3 rounded-card border border-gray-200 bg-white p-4">
      <h2 id="my-guardian-title" className="text-section font-bold">
        연결된 보호자
      </h2>
      <div className="flex items-center gap-3">
        <span className="flex h-10 w-10 flex-none items-center justify-center rounded-full bg-sky-100 text-sky-700">
          <Icon name="supervisor_account" size={22} />
        </span>
        <div className="flex min-w-0 flex-col">
          <p className="truncate text-body font-bold">{guardian.guardianNickname}</p>
          <p className="text-label text-gray-500">{formatDateLabel(splitDateTime(guardian.connectedAt).date)}에 연결</p>
        </div>
      </div>
      <FieldHint>보호자는 내가 공개한 기록만 볼 수 있어요.</FieldHint>
      <Button variant="outline" onClick={() => setConfirming(true)} className="flex w-full items-center justify-center gap-1.5">
        <Icon name="link_off" size={20} />
        연결 해제
      </Button>
      {error && <FieldHint tone="error">{error}</FieldHint>}

      <ConfirmDialog
        open={confirming}
        title="보호자 연결을 해제할까요?"
        description={`해제하면 ${guardian.guardianNickname}님이 내 기록을 더 볼 수 없어요. 다시 연결하면 공개 범위는 모두 비공개로 돌아가요.`}
        confirmLabel="연결 해제"
        confirmIcon="link_off"
        pending={disconnecting}
        onConfirm={disconnect}
        onCancel={() => setConfirming(false)}
      />
    </section>
  )
}
