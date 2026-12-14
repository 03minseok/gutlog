import type { ReactNode } from 'react'
import { selectionTone } from './selection'

interface ScaleOption<T> {
  value: T
  label: ReactNode
  /** 숫자 아래 작은 설명 (배변 필터의 "경미") */
  sub?: string
  ariaLabel?: string
}

interface NumberScaleProps<T> {
  options: readonly ScaleOption<T>[]
  value: T | null
  onChange: (value: T | null) => void
  /** 묶음 이름 (aria-labelledby) */
  labelledBy?: string
  /**
   * radio: 하나를 고른다(통증 척도·하루 복용 횟수).
   * toggle: 하나만 켜고, 다시 누르면 끈다(배변 필터의 통증) — aria-pressed
   */
  mode?: 'radio' | 'toggle'
}

/**
 * 숫자 척도 — 칸을 한 줄로 나눠 숫자 하나를 고른다. h-11(설명이 있으면 h-12), rounded-control.
 * 선택 규칙은 다른 고르는 컨트롤과 같다(하늘). 심한 정도를 색으로 나타내지 않는다.
 */
export function NumberScale<T extends string | number>({ options, value, onChange, labelledBy, mode = 'radio' }: NumberScaleProps<T>) {
  const radio = mode === 'radio'
  return (
    <div
      role={radio ? 'radiogroup' : 'group'}
      aria-labelledby={labelledBy}
      className="grid gap-1.5"
      style={{ gridTemplateColumns: `repeat(${options.length}, minmax(0, 1fr))` }}
    >
      {options.map((option) => {
        const selected = option.value === value
        return (
          <button
            key={String(option.value)}
            type="button"
            role={radio ? 'radio' : undefined}
            aria-checked={radio ? selected : undefined}
            aria-pressed={radio ? undefined : selected}
            aria-label={option.ariaLabel}
            onClick={() => onChange(!radio && selected ? null : option.value)}
            className={
              `flex flex-col items-center justify-center rounded-control leading-tight tabular-nums transition-colors focus-ring ${option.sub ? 'h-12 text-label' : 'h-11 text-body'} ` +
              selectionTone(selected)
            }
          >
            {option.label}
            {option.sub && <span className="text-caption font-medium text-gray-500">{option.sub}</span>}
          </button>
        )
      })}
    </div>
  )
}
