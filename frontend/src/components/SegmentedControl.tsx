interface Option<T extends string> {
  value: T
  label: string
}

interface SegmentedControlProps<T extends string> {
  label: string
  options: readonly Option<T>[]
  value: T | null
  onChange: (value: T) => void
  /** 트랙 배경 (기본 gray-100). 카테고리 색 면 위에서는 'bg-white/70' */
  track?: string
  /** 저장 중처럼 고를 수 없을 때. 선택은 그대로 보이고 흐려진다. */
  disabled?: boolean
}

/**
 * 트랙 gray-100, p-1, rounded-control, gap-1. 항목 h-11, rounded-inner(트랙 안 항목).
 * 선택: 흰 배경 + ink 700 + shadow-seg / 비선택: gray-500 500.
 */
export function SegmentedControl<T extends string>({ label, options, value, onChange, track = 'bg-gray-100', disabled = false }: SegmentedControlProps<T>) {
  return (
    <div
      role="radiogroup"
      aria-label={label}
      aria-disabled={disabled || undefined}
      className={`grid gap-1 rounded-control p-1 ${track}`}
      style={{ gridTemplateColumns: `repeat(${options.length}, minmax(0, 1fr))` }}
    >
      {options.map((option) => {
        const selected = option.value === value
        return (
          <button
            key={option.value}
            type="button"
            role="radio"
            aria-checked={selected}
            onClick={() => onChange(option.value)}
            disabled={disabled}
            className={
              'h-11 rounded-inner text-body transition-colors focus-ring disabled:cursor-not-allowed disabled:opacity-60 ' +
              (selected ? 'bg-white font-bold text-ink shadow-seg' : 'bg-transparent font-medium text-gray-500 enabled:hover:text-ink')
            }
          >
            {option.label}
          </button>
        )
      })}
    </div>
  )
}
