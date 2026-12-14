import { useEffect, useId, useRef } from 'react'
import { Button } from './Button'
import { Icon } from './Icon'

interface ConfirmDialogProps {
  open: boolean
  title: string
  description?: string
  confirmLabel: string
  /** 취소 버튼 글자. null이면 확인 버튼 하나만 두는 안내창이 되고, Esc·바탕을 눌러도 닫히지 않는다. */
  cancelLabel?: string | null
  /** 확인 버튼 앞 아이콘 (기본: 삭제). null이면 아이콘 없음 */
  confirmIcon?: string | null
  /** 확인 버튼 모양 (기본: destructive). 안내창은 primary */
  confirmVariant?: 'destructive' | 'primary'
  /** 확인 요청 중이면 버튼을 막는다. */
  pending?: boolean
  onConfirm: () => void
  onCancel: () => void
}

/**
 * 되돌릴 수 없는 동작 전에 띄우는 확인창. 화면 가운데에 뜬다. (흰 면, rounded-sheet, 좌우 여백 24)
 * 빨강은 혈변 전용이라, 위험한 동작은 아이콘 + 문구 + 확인 단계로 구분한다.
 * cancelLabel을 null로 주면 반드시 확인해야 하는 안내창(버튼 하나, primary)으로 쓴다.
 */
export function ConfirmDialog({
  open,
  title,
  description,
  confirmLabel,
  cancelLabel = '취소',
  confirmIcon = 'delete',
  confirmVariant = 'destructive',
  pending = false,
  onConfirm,
  onCancel,
}: ConfirmDialogProps) {
  const titleId = useId()
  const descId = useId()
  const cancelRef = useRef<HTMLButtonElement>(null)
  const confirmRef = useRef<HTMLButtonElement>(null)
  const dismissible = cancelLabel !== null

  useEffect(() => {
    if (!open) return
    // 실수로 확인되지 않도록 기본 포커스는 취소에 둔다. 안내창은 확인 버튼뿐이라 거기에 둔다.
    ;(dismissible ? cancelRef : confirmRef).current?.focus()
    if (!dismissible) return
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !pending) onCancel()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [open, pending, onCancel, dismissible])

  if (!open) return null

  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-ink/40 px-6" onClick={() => dismissible && !pending && onCancel()}>
      <div
        role="alertdialog"
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={description ? descId : undefined}
        onClick={(e) => e.stopPropagation()}
        className="flex w-full max-w-[340px] flex-col gap-5 rounded-sheet bg-white px-5 pt-6 pb-5 shadow-float"
      >
        <div className="flex flex-col gap-1.5">
          <h2 id={titleId} className="text-heading font-bold">
            {title}
          </h2>
          {description && (
            <p id={descId} className="text-body text-gray-700">
              {description}
            </p>
          )}
        </div>
        <div className={`grid gap-2 ${dismissible ? 'grid-cols-2' : 'grid-cols-1'}`}>
          {dismissible && (
            <Button ref={cancelRef} variant="secondary" onClick={onCancel} disabled={pending}>
              {cancelLabel}
            </Button>
          )}
          <Button ref={confirmRef} variant={confirmVariant} onClick={onConfirm} disabled={pending}>
            {confirmIcon && <Icon name={confirmIcon} size={20} />}
            {confirmLabel}
          </Button>
        </div>
      </div>
    </div>
  )
}
