import { ErrorRow } from './ErrorRow'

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
        <ErrorRow message={error} onRetry={onRetry} />
      ) : (
        <p role="status" className="text-center text-body text-gray-500">
          불러오는 중…
        </p>
      )}
    </div>
  )
}
