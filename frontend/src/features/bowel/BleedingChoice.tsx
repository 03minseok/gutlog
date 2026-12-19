import { useId } from 'react'
import { SelectTile } from '../../components/SelectTile'

interface BleedingChoiceProps {
  /** 아직 고르지 않았으면 null */
  value: boolean | null
  onChange: (value: boolean) => void
}

/**
 * 혈변 — "없음 / 있음" 2칸 선택 타일(SelectTile, 아이콘 배치). 기본값 없음: 고르지 않으면 저장할 수 없다.
 * 없음 선택: 하늘 선택 규칙 + check_circle. 있음 선택: blood 타일(blood-bg 면 + blood 테두리 + 채운 물방울 + blood 글자).
 * 응급 기호는 쓰지 않는다 — 눈에 띄되 불안을 키우지 않게.
 */
export function BleedingChoice({ value, onChange }: BleedingChoiceProps) {
  const titleId = useId()
  return (
    <div className="flex flex-col gap-2">
      <span id={titleId} className="text-body font-bold">
        혈변이 있었나요?
      </span>
      <div role="radiogroup" aria-labelledby={titleId} className="grid grid-cols-2 gap-2">
        <SelectTile title="없음" description="보이지 않았어요" icon="do_not_disturb_on" selected={value === false} onSelect={() => onChange(false)} />
        <SelectTile title="있음" description="피가 섞여 있었어요" icon="water_drop" tone="blood" selected={value === true} onSelect={() => onChange(true)} />
      </div>
    </div>
  )
}
