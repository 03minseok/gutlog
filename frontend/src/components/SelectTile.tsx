import { Icon } from './Icon'
import { selectionTone } from './selection'

interface SelectTileProps {
  title: string
  description?: string
  selected: boolean
  onSelect: () => void
  /**
   * sky: 기본 선택 규칙.
   * blood: 혈변 "있음"만 — 고르면 blood-bg 면 + blood 테두리 + 채운 물방울 + blood 글자. (빨강은 혈변에만)
   */
  tone?: 'sky' | 'blood'
  /**
   * 왼쪽 아이콘(22). 있으면 [아이콘 · 제목/설명] 배치(혈변 없음/있음), 없으면 [제목 · 오른쪽 라디오] 배치(질환 종류).
   * sky 타일은 고르면 아이콘이 check_circle로 바뀐다. blood 타일은 같은 아이콘을 채운다.
   */
  icon?: string
}

/**
 * 선택 타일 (min-h 64 / 아이콘 배치 56, rounded-control). 라디오 그룹 안에서 쓴다. 설명이 있는 큰 선택지에 쓰고, 짧은 값은 Chip.
 * 비선택: 1.5px gray-400 / 흰 면 / 빈 원 gray-400. 선택: 하늘 규칙 + check_circle — 색만으로 구분하지 않도록 아이콘도 바꾼다.
 */
export function SelectTile({ title, description, selected, onSelect, tone = 'sky', icon }: SelectTileProps) {
  const blood = tone === 'blood' && selected
  const surface = blood ? 'border-control border-blood bg-blood-bg font-bold text-blood' : selectionTone(selected)

  if (icon) {
    const iconName = selected && tone === 'sky' ? 'check_circle' : icon
    const iconColor = !selected ? 'text-gray-400' : blood ? 'text-blood' : 'text-sky-700'
    return (
      <button
        type="button"
        role="radio"
        aria-checked={selected}
        onClick={onSelect}
        className={`flex min-h-14 items-center gap-2.5 rounded-control px-3 text-left transition-colors focus-ring ${surface}`}
      >
        <Icon name={iconName} size={22} filled={selected} className={`flex-none ${iconColor}`} />
        <span className="flex min-w-0 flex-col">
          <span className={`text-body font-bold ${blood ? 'text-blood' : 'text-ink'}`}>{title}</span>
          {description && <span className="text-caption font-normal text-gray-700">{description}</span>}
        </span>
      </button>
    )
  }

  return (
    <button
      type="button"
      role="radio"
      aria-checked={selected}
      onClick={onSelect}
      className={`flex min-h-16 flex-col justify-center gap-0.5 rounded-control px-3.5 py-3 text-left transition-colors focus-ring ${surface}`}
    >
      <span className="flex w-full items-center justify-between gap-2">
        <span className="text-body text-ink">{title}</span>
        <Icon
          name={selected ? 'check_circle' : 'radio_button_unchecked'}
          size={20}
          filled={selected}
          className={selected ? 'text-sky-700' : 'text-gray-400'}
        />
      </span>
      {description && <span className="text-caption font-normal text-gray-500">{description}</span>}
    </button>
  )
}
