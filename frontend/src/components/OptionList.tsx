import type { ReactNode } from 'react'
import { Icon } from './Icon'

interface ListOption<T> {
  value: T
  /** 앞의 짧은 이름 ("4형") */
  title: string
  /** 늘 보이는 설명 ("매끈한 소시지 모양") */
  description?: string
}

interface OptionListProps<T> {
  options: readonly ListOption<T>[]
  value: T | null
  onChange: (value: T) => void
  labelledBy?: string
  /** 줄 오른쪽에 더 붙일 것 (없으면 라디오 아이콘만) */
  trailing?: (option: ListOption<T>) => ReactNode
}

/**
 * 세로 선택 목록 — 한 카드(1.5px gray-400, rounded-card) 안에 줄(min-h 44)을 쌓고 줄 사이 1px gray-200.
 * 설명이 늘 보여 고르기 전에도 차이를 알 수 있다. 선택 줄: sky-100 면 + 이름 700 + check_circle(sky-700).
 */
export function OptionList<T extends string | number>({ options, value, onChange, labelledBy, trailing }: OptionListProps<T>) {
  return (
    <div role="radiogroup" aria-labelledby={labelledBy} className="overflow-hidden rounded-card border-control border-gray-400 bg-white">
      {options.map((option, index) => {
        const selected = option.value === value
        return (
          <button
            key={String(option.value)}
            type="button"
            role="radio"
            aria-checked={selected}
            onClick={() => onChange(option.value)}
            className={
              'flex min-h-11 w-full items-center gap-2.5 px-3.5 py-1.5 text-left transition-colors focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-sky-700 ' +
              (index > 0 ? 'border-t border-gray-200 ' : '') +
              (selected ? 'bg-sky-100' : 'hover:bg-gray-50')
            }
          >
            <span className="min-w-0 flex-1 text-body">
              <span className={selected ? 'font-bold' : 'font-semibold'}>{option.title}</span>
              {option.description && <span className="text-gray-700"> · {option.description}</span>}
            </span>
            {trailing?.(option)}
            <Icon
              name={selected ? 'check_circle' : 'radio_button_unchecked'}
              size={20}
              filled={selected}
              className={`flex-none ${selected ? 'text-sky-700' : 'text-gray-400'}`}
            />
          </button>
        )
      })}
    </div>
  )
}
