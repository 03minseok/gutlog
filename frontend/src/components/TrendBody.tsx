import type { ReactNode } from 'react'
import { EmptyState } from './EmptyState'
import { ErrorRow } from './ErrorRow'

/** 추이 그래프 자리의 상태: 불러오는 중 / 오류 / 기록 없음 / 그래프 (체중·수면) */
export function TrendBody({
  status,
  count,
  message,
  onRetry,
  emptyText,
  children,
}: {
  status: 'loading' | 'ready' | 'error'
  count: number
  message: string | null
  onRetry: () => void
  emptyText: string
  children: ReactNode
}) {
  if (status === 'loading' && count === 0) return <div aria-hidden="true" className="h-36 animate-pulse rounded-control bg-gray-100" />
  if (status === 'error') return <ErrorRow message={message} onRetry={onRetry} />
  if (count === 0) return <EmptyState message={emptyText} />
  return <>{children}</>
}
