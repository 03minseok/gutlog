import { FieldHint } from './FieldHint'
import { Icon } from './Icon'

/**
 * 불러오기 실패 한 줄: 1px error-border + error-bg 상자, 왼쪽 오류 문구(FieldHint) + 오른쪽 "다시 시도"(refresh).
 * 요청 오류 상자(NoticeBox)와 같은 면·테두리다.
 */
export function ErrorRow({ message, onRetry }: { message: string | null; onRetry?: () => void }) {
  return (
    <div className="flex min-h-14 items-center justify-between gap-2 rounded-card border border-error-border bg-error-bg py-1.5 pr-1.5 pl-4">
      <FieldHint tone="error">{message ?? '불러오지 못했어요'}</FieldHint>
      {onRetry && (
        <button
          type="button"
          onClick={onRetry}
          className="flex h-11 flex-none items-center gap-1 rounded-control px-3 text-label font-semibold text-ink hover:bg-white/70 focus-ring"
        >
          <Icon name="refresh" size={18} />
          다시 시도
        </button>
      )}
    </div>
  )
}
