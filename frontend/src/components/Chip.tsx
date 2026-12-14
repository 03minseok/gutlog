import type { ButtonHTMLAttributes, ReactNode } from 'react'
import { Icon } from './Icon'
import { selectionTone } from './selection'

interface ChipProps extends Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'children'> {
  /**
   * 있으면 선택 칩(시간대·투여 간격·배변 필터·약 제형/분류) — 고르면 앞에 check 16, aria-pressed.
   * 없으면 행동 칩(자주 먹은 음식) — 앞에 add 16, 누르면 바로 무언가를 한다.
   */
  selected?: boolean
  children: ReactNode
}

/** 짧은 값 하나를 고르는 알약(pill): rounded-full, 높이 44, 1.5px. 설명이 있는 큰 선택지는 SelectTile. */
export function Chip({ selected, type = 'button', className = '', children, ...rest }: ChipProps) {
  const isAction = selected === undefined
  return (
    <button
      type={type}
      aria-pressed={isAction ? undefined : selected}
      className={`flex min-h-11 max-w-full items-center justify-center gap-1 rounded-full px-3.5 text-body transition-colors focus-ring ${selectionTone(!!selected)} ${className}`}
      {...rest}
    >
      {isAction ? (
        <Icon name="add" size={16} className="-ml-0.5 flex-none text-gray-500" />
      ) : (
        selected && <Icon name="check" size={16} className="-ml-0.5 flex-none text-sky-700" />
      )}
      {children}
    </button>
  )
}
