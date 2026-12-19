import type { ReactNode } from 'react'
import { Icon } from './Icon'

interface CheckRowProps {
  checked: boolean
  onChange: (checked: boolean) => void
  disabled?: boolean
  /**
   * main: 큰 체크 행(약관 "전체 동의", 건강정보 동의) — min-h 52, check_circle 22, 체크하면 sky-100 면.
   *   boxed면 혼자 서는 상자(1.5px gray-400, rounded-control), 아니면 묶음 상자 안의 첫 줄.
   * item: 묶음 안의 항목 — min-h 44, check 20, 배경 없음.
   */
  kind?: 'main' | 'item'
  boxed?: boolean
  className?: string
  children: ReactNode
}

// 묶음 상자(overflow-hidden) 안에서는 바깥 링이 잘리므로 안쪽에 그린다.
const INSET_FOCUS = 'focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-sky-700'

/** 체크 한 줄 (role="checkbox"). 체크 = sky-700 아이콘(+ main은 sky-100 면), 미체크 = gray-400 아이콘. */
export function CheckRow({ checked, onChange, disabled = false, kind = 'item', boxed = false, className = '', children }: CheckRowProps) {
  const main = kind === 'main'
  const frame = boxed ? `rounded-control border-control ${checked ? 'border-sky-700' : 'border-gray-400'}` : ''
  return (
    <button
      type="button"
      role="checkbox"
      aria-checked={checked}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      className={
        `flex w-full items-center gap-2.5 px-3.5 text-left ${boxed ? 'focus-ring' : INSET_FOCUS} ${main ? 'min-h-13 py-2.5' : 'min-h-11'} ` +
        `${main ? (checked ? 'bg-sky-100' : 'bg-white') : ''} ${frame} ${className}`
      }
    >
      <Icon
        name={main ? 'check_circle' : 'check'}
        size={main ? 22 : 20}
        filled={main}
        className={`flex-none ${checked ? 'text-sky-700' : 'text-gray-400'}`}
      />
      <span className="min-w-0 text-body break-keep text-ink">{children}</span>
    </button>
  )
}
