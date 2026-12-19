import type { ReactNode } from 'react'
import { Icon } from './Icon'

interface StatusChipProps {
  /** neutral: gray-100 면 + gray-700 · ok: ok-bg 면 + ok (조건 충족, 예: 다 먹음) */
  tone?: 'neutral' | 'ok'
  /** 앞 아이콘 (14) */
  icon?: string
  /** 이미 색이 있는 면(혈변 카드) 위에서는 흰 면 */
  onTint?: boolean
  children: ReactNode
}

/**
 * 누를 수 없는 상태 표시 칩: rounded-full, px-2 py-0.5, 13/600.
 * 통증("통증 1 · 약함"), 복용 중단, 비활성, 복용 중, 다 먹음/n회 남음.
 */
export function StatusChip({ tone = 'neutral', icon, onTint = false, children }: StatusChipProps) {
  const color = tone === 'ok' ? 'bg-ok-bg text-ok' : `${onTint ? 'bg-white' : 'bg-gray-100'} text-gray-700`
  return (
    <span className={`inline-flex flex-none items-center gap-0.5 rounded-full px-2 py-0.5 text-label font-semibold whitespace-nowrap tabular-nums ${color}`}>
      {icon && <Icon name={icon} size={14} filled />}
      {children}
    </span>
  )
}
