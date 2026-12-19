import { useId, useState, type ReactNode } from 'react'
import { Link } from 'react-router'
import { ErrorRow } from '../../components/ErrorRow'
import { Icon } from '../../components/Icon'
import { MoreButton } from '../../components/MoreButton'
import { useRecordFormLinkState } from '../../components/recordForm'
import { SkeletonCards } from '../../components/Skeleton'
import { TextLink } from '../../components/TextLink'
import type { DayRecordsState } from './useDayRecords'

interface RecordSectionProps<T> {
  title: string
  icon: string
  /** 섹션 배경색 (예: 'bg-meal-bg'). 식사·배변·복약을 서로 다른 면으로 묶어 구분한다. */
  panel: string
  /** 아이콘 색 (예: 'text-meal'). 아이콘 박스는 배경 위에서 보이도록 흰 면이다. */
  iconColor: string
  /** 빈 상태 (EmptyState) */
  emptyMessage: ReactNode
  state: DayRecordsState<T>
  onRetry: () => void
  /** 헤더의 "N회" 오른쪽에 붙는 요소 (예: 혈변 배지) */
  badge?: ReactNode
  /** 헤더 숫자를 바꾼다. 기본은 "N회" (예: 복약은 "2 / 3") */
  countLabel?: string
  /** 헤더 오른쪽 끝 (예: "내 약 관리" 링크) */
  action?: ReactNode
  /** 아이콘·이름을 누르면 갈 상세 화면 */
  detailTo?: string
  /** 이 개수까지만 보여주고 나머지는 "더보기"로 펼친다. (없으면 모두) */
  collapseAfter?: number
  getKey: (item: T) => number
  renderItem: (item: T) => ReactNode
}

/** 기록 탭의 하루치 섹션: 헤더(아이콘·제목·N회) + 로딩·오류(다시 시도)·빈 상태·카드 목록 */
export function RecordSection<T>({
  title,
  icon,
  panel,
  iconColor,
  emptyMessage,
  state,
  onRetry,
  badge,
  countLabel,
  action,
  detailTo,
  collapseAfter,
  getKey,
  renderItem,
}: RecordSectionProps<T>) {
  const titleId = useId()
  const listId = useId()
  const [expanded, setExpanded] = useState(false)
  return (
    <section className={`flex flex-col gap-3 rounded-card px-3 pt-2 pb-3 ${panel}`} aria-labelledby={titleId}>
      <div className="flex items-center gap-2 px-1">
        {/* 아이콘·이름을 누르면 이 기록의 상세 화면으로 간다. (상세 화면 안에서는 링크 없이) */}
        {detailTo ? (
          <Link
            to={detailTo}
            aria-label={`${title} 자세히 보기`}
            className="-my-2 -ml-1 flex h-11 items-center gap-2 rounded-control pr-0.5 pl-1 focus-ring"
          >
            <SectionTitle id={titleId} title={title} icon={icon} iconColor={iconColor} />
            <Icon name="chevron_right" size={18} className="-ml-1 text-gray-400" />
          </Link>
        ) : (
          <span className="-ml-1 flex items-center gap-2 pl-1">
            <SectionTitle id={titleId} title={title} icon={icon} iconColor={iconColor} />
          </span>
        )}
        {state.status === 'ready' && (
          <span className="text-label font-medium text-gray-500 tabular-nums">{countLabel ?? `${state.items.length}회`}</span>
        )}
        {state.status === 'ready' && badge}
        {action && <span className="ml-auto">{action}</span>}
      </div>

      {state.status === 'loading' && <SkeletonCards />}
      {state.status === 'error' && <ErrorRow message={state.message} onRetry={onRetry} />}
      {state.status === 'ready' && state.items.length === 0 && emptyMessage}

      {state.status === 'ready' && state.items.length > 0 && (
        <CollapsibleList
          id={listId}
          items={state.items}
          limit={collapseAfter}
          expanded={expanded}
          onToggle={() => setExpanded((v) => !v)}
          getKey={getKey}
          renderItem={renderItem}
        />
      )}
    </section>
  )
}

/** 섹션 제목: 28px 흰 아이콘 박스(카테고리색 아이콘) + 이름 16/700 */
function SectionTitle({ id, title, icon, iconColor }: { id: string; title: string; icon: string; iconColor: string }) {
  return (
    <>
      <span className={`flex h-7 w-7 items-center justify-center rounded-inner bg-white ${iconColor}`}>
        <Icon name={icon} size={16} />
      </span>
      <h2 id={id} className="text-section font-bold">
        {title}
      </h2>
    </>
  )
}

interface CollapsibleListProps<T> {
  id: string
  items: T[]
  limit?: number
  expanded: boolean
  onToggle: () => void
  getKey: (item: T) => number
  renderItem: (item: T) => ReactNode
}

/**
 * 카드 목록. limit보다 많으면 limit개만 보여주고 아래 "더보기 (N개)" 버튼으로 펼친다. 펼치면 "접기"로 다시 접는다.
 * 버튼은 MoreButton.
 */
function CollapsibleList<T>({ id, items, limit, expanded, onToggle, getKey, renderItem }: CollapsibleListProps<T>) {
  const collapsible = limit !== undefined && items.length > limit
  const visible = collapsible && !expanded ? items.slice(0, limit) : items
  return (
    <>
      <ul id={id} className="flex flex-col gap-2">
        {visible.map((item) => (
          <li key={getKey(item)}>{renderItem(item)}</li>
        ))}
      </ul>
      {collapsible && (
        <MoreButton expanded={expanded} hiddenCount={items.length - (limit ?? 0)} controls={id} onToggle={onToggle} />
      )}
    </>
  )
}

/** 섹션 헤더 오른쪽 "＋ 추가" 링크. 기록이 이미 있는 날에도 새 기록을 바로 쓸 수 있게 한다. */
export function AddRecordLink({ to, label }: { to: string; label: string }) {
  const formLinkState = useRecordFormLinkState()
  return (
    <TextLink kind="add" to={to} state={formLinkState} ariaLabel={`${label} 추가`}>
      추가
    </TextLink>
  )
}
