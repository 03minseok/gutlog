import { useId, type ReactNode } from 'react'
import { Link } from 'react-router'
import { Icon } from '../../components/Icon'

interface DailyValueSectionProps {
  title: string
  icon: string
  /** 아이콘·이름을 누르면 갈 상세 화면 (추이 그래프) */
  detailTo: string
  children: ReactNode
}

/**
 * 기록 탭의 "하루 한 값" 섹션 틀 (수면·체중). 하루에 한 번, 숫자 하나라 카테고리 색 없이 흰 카드(1px gray-200)로 묶고,
 * 아이콘 박스는 gray-100 면 + gray-700 아이콘이다. 입력칸(또는 보기만 값 줄)이 섹션 안에 바로 들어간다.
 */
export function DailyValueSection({ title, icon, detailTo, children }: DailyValueSectionProps) {
  const titleId = useId()
  return (
    <section className="flex flex-col gap-3 rounded-card border border-gray-200 bg-white px-3 pt-2 pb-3" aria-labelledby={titleId}>
      <div className="flex items-center gap-2 px-1">
        <Link
          to={detailTo}
          aria-label={`${title} 자세히 보기`}
          className="-my-2 -ml-1 flex h-11 items-center gap-2 rounded-control pr-0.5 pl-1 focus-ring"
        >
          <span className="flex h-7 w-7 items-center justify-center rounded-inner bg-gray-100 text-gray-700">
            <Icon name={icon} size={16} />
          </span>
          <h2 id={titleId} className="text-section font-bold">
            {title}
          </h2>
          <Icon name="chevron_right" size={18} className="-ml-1 text-gray-400" />
        </Link>
      </div>
      <div className="px-1">{children}</div>
    </section>
  )
}

interface DailyValueRowProps {
  /** 왼쪽 설명 (예: "오늘 일어나기까지", "오늘 체중") */
  label: string
  loading: boolean
  /** 기록 값. null이면 "기록 없음" */
  value: string | null
  /** 값 앞에 붙는 배지 (예: 보호자 작성) */
  badge?: ReactNode
}

/**
 * 보기만일 때 입력칸 자리에 두는 한 줄: gray-100 rounded-control(min-h-11) — 설명 15 gray-700 + 오른쪽 값 15/700.
 * 값이 없으면 "기록 없음". 누를 것이 없다.
 */
export function DailyValueRow({ label, loading, value, badge }: DailyValueRowProps) {
  return (
    <div className="flex min-h-11 items-center justify-between gap-2 rounded-control bg-gray-100 px-3">
      <span className="text-body text-gray-700">{label}</span>
      {loading ? (
        <span role="status" aria-label="불러오는 중" className="h-4 w-16 animate-pulse rounded-control bg-gray-200" />
      ) : value !== null ? (
        <span className="flex items-center gap-2">
          {badge}
          <span className="text-body font-bold text-ink tabular-nums">{value}</span>
        </span>
      ) : (
        <span className="text-label font-semibold text-gray-500">기록 없음</span>
      )}
    </div>
  )
}
