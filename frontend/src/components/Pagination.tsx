import { IconButton } from './IconButton'

interface PaginationProps {
  /** 지금 페이지 (1부터) */
  page: number
  totalPages: number
  onChange: (page: number) => void
  /** 한 번에 보여줄 페이지 번호 수 */
  window?: number
}

/**
 * 페이지 번호 줄: ‹ 1 2 3 4 5 ›. 번호는 지금 페이지를 가운데에 두고 최대 5개.
 * 번호 h-11 min-w-11 rounded-control 15. 지금 페이지 = ink 면 + 흰 글자 700(달력의 "보고 있는 날"과 같은 지금 위치 표시),
 * 나머지 gray-700 500 + hover gray-100. 첫 페이지에서 ‹, 마지막 페이지에서 › 는 비활성(gray-400).
 * 페이지가 1개 이하면 그리지 않는다.
 */
export function Pagination({ page, totalPages, onChange, window = 5 }: PaginationProps) {
  if (totalPages <= 1) return null

  const start = Math.max(1, Math.min(page - Math.floor(window / 2), totalPages - window + 1))
  const end = Math.min(totalPages, start + window - 1)
  const pages = Array.from({ length: end - start + 1 }, (_, i) => start + i)

  return (
    <nav aria-label="페이지" className="flex items-center justify-center gap-1">
      <IconButton
        icon="chevron_left"
        label="이전 페이지"
        className="text-gray-700"
        disabled={page <= 1}
        onClick={() => onChange(page - 1)}
      />
      {pages.map((p) => {
        const current = p === page
        return (
          <button
            key={p}
            type="button"
            onClick={() => !current && onChange(p)}
            aria-current={current ? 'page' : undefined}
            aria-label={`${p}페이지`}
            className={
              'flex h-11 min-w-11 items-center justify-center rounded-control px-2 text-body tabular-nums focus-ring ' +
              (current ? 'bg-ink font-bold text-white' : 'font-medium text-gray-700 hover:bg-gray-100')
            }
          >
            {p}
          </button>
        )
      })}
      <IconButton
        icon="chevron_right"
        label="다음 페이지"
        className="text-gray-700"
        disabled={page >= totalPages}
        onClick={() => onChange(page + 1)}
      />
    </nav>
  )
}
