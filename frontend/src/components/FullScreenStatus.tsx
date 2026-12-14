import { FieldHint } from './FieldHint'
import { Icon } from './Icon'

interface FullScreenStatusProps {
  /** 없으면 "불러오는 중" */
  error?: string | null
  onRetry?: () => void
}

/**
 * 화면을 그리기 전에 꼭 필요한 정보(내 정보, 연결된 환자)를 받는 동안 보여주는 전체 화면.
 * 받는 중이면 가운데 "불러오는 중…", 실패하면 오류 상자 + "다시 시도".
 */
export function FullScreenStatus({ error = null, onRetry }: FullScreenStatusProps) {
  return (
    <div className="mx-auto flex min-h-dvh w-full max-w-[430px] flex-col justify-center bg-gray-50 px-4">
      {error ? (
        <div className="flex min-h-14 items-center justify-between gap-2 rounded-card border border-error-border bg-error-bg py-1.5 pr-1.5 pl-4">
          <FieldHint tone="error">{error}</FieldHint>
          {onRetry && (
            <button
              type="button"
              onClick={onRetry}
              className="flex h-11 flex-none items-center gap-1 rounded-control px-3 text-label font-semibold text-ink hover:bg-white/70"
            >
              <Icon name="refresh" size={18} />
              다시 시도
            </button>
          )}
        </div>
      ) : (
        <p role="status" className="text-center text-body text-gray-500">
          불러오는 중…
        </p>
      )}
    </div>
  )
}
