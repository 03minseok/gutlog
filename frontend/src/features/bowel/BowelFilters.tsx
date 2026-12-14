import { useId, useState, type ReactNode } from 'react'
import { Chip } from '../../components/Chip'
import { Icon } from '../../components/Icon'
import { NumberScale } from '../../components/NumberScale'
import { ToolBarButton } from '../record/CategoryDetail'
import { BRISTOL_OPTIONS, painLevelInfo } from './constants'
import { filterSummary, isFilterActive, PAIN_FILTER_LEVELS, type BowelFilterValue } from './filter'

interface BowelFiltersProps {
  value: BowelFilterValue
  onChange: (next: BowelFilterValue) => void
}

/**
 * 배변 필터 — 달력 아래 도구 칸(식사 검색창·복약 내 약 관리와 같은 크기, h-12 꽉 찬 너비).
 * - 칸: tune 아이콘 + "필터: 혈변 · 통증 · 형태"(조건이 없을 때 gray-500) 또는 "혈변 · 통증 4 이상 · 5·6형" + 오른쪽 ⌄/⌃.
 *   조건이 있으면 오른쪽 끝에 X(필터 지우기, 44px).
 * - 칸을 누르면 아래 흰 칸이 열린다: 혈변 칩(물방울 + "혈변 있는 기록만") · 통증 척도 "1 이상 경미 … 5 매우 심함"(하나) · 형태 칩 1형~7형(여러 개). 켠 것은 하늘 선택 규칙.
 *   조건은 모두 만족해야 한다(AND). 켜고 끌 때마다 바로 거른다.
 */
export function BowelFilters({ value, onChange }: BowelFiltersProps) {
  const [open, setOpen] = useState(false)
  const active = isFilterActive(value)

  return (
    <div className="flex flex-col gap-2">
      <ToolBarButton
        icon="tune"
        label={active ? filterSummary(value) : <span className="text-gray-500">필터: 혈변 · 통증 · 형태</span>}
        onClick={() => setOpen((v) => !v)}
        expanded={open}
        indicator={open ? 'expand_less' : 'expand_more'}
        trailing={
          active && (
            <button
              type="button"
              onClick={() => onChange({ bleeding: false, pain: null, types: [] })}
              aria-label="필터 지우기"
              className="flex h-11 w-11 flex-none items-center justify-center rounded-control text-gray-500"
            >
              <Icon name="close" size={18} />
            </button>
          )
        }
      />

      {open && (
        <div className="flex flex-col gap-3 rounded-card border border-gray-200 bg-white p-3">
          <FilterRow label="혈변">
            <Chip selected={value.bleeding} onClick={() => onChange({ ...value, bleeding: !value.bleeding })} className="self-start">
              <Icon name="water_drop" size={16} filled className="flex-none text-blood" />
              혈변 있는 기록만
            </Chip>
          </FilterRow>

          <FilterRow label="통증">
            {(labelId) => (
              <NumberScale
                mode="toggle"
                labelledBy={labelId}
                options={PAIN_OPTIONS}
                value={value.pain}
                onChange={(pain) => onChange({ ...value, pain })}
              />
            )}
          </FilterRow>

          <FilterRow label="형태">
            <div className="flex flex-wrap gap-2">
              {BRISTOL_OPTIONS.map((option) => {
                const on = value.types.includes(option.value)
                return (
                  <Chip
                    key={option.value}
                    selected={on}
                    aria-label={`${option.type} ${option.description}`}
                    onClick={() =>
                      onChange({ ...value, types: on ? value.types.filter((t) => t !== option.value) : [...value.types, option.value] })
                    }
                    className="tabular-nums"
                  >
                    {option.type}
                  </Chip>
                )
              })}
            </div>
            <p className="px-0.5 pt-1 text-caption text-gray-500">
              {value.types.length === 0
                ? '여러 개를 고를 수 있어요'
                : BRISTOL_OPTIONS.filter((o) => value.types.includes(o.value))
                    .map((o) => `${o.type} ${o.description}`)
                    .join(' · ')}
            </p>
          </FilterRow>
        </div>
      )}
    </div>
  )
}

/** 통증: "1 이상 경미" … "5 매우 심함" 5칸. 하나만 켜고, 다시 누르면 끈다. */
const PAIN_OPTIONS = PAIN_FILTER_LEVELS.map((level) => ({
  value: level,
  label: <span className="font-semibold">{level === 5 ? '5' : `${level} 이상`}</span>,
  sub: painLevelInfo(level).label,
}))

/** 필터 칸 안의 한 묶음: 이름 13/600 gray-700 + 고르는 버튼들. 안쪽이 이름 id를 써야 하면 함수로 받는다. */
function FilterRow({ label, children }: { label: string; children: ReactNode | ((labelId: string) => ReactNode) }) {
  const id = useId()
  return (
    <div role="group" aria-labelledby={id} className="flex flex-col gap-1.5">
      <span id={id} className="px-0.5 text-label font-semibold text-gray-700">
        {label}
      </span>
      {typeof children === 'function' ? children(id) : children}
    </div>
  )
}
