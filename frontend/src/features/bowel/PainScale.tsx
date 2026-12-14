import { useId } from 'react'
import { NumberScale } from '../../components/NumberScale'
import { PAIN_MAX, PAIN_MIN, painLevelInfo } from './constants'

interface PainScaleProps {
  /** 아직 고르지 않았으면 null */
  value: number | null
  onChange: (value: number) => void
}

const OPTIONS = Array.from({ length: PAIN_MAX - PAIN_MIN + 1 }, (_, i) => PAIN_MIN + i).map((level) => ({
  value: level,
  label: level,
  ariaLabel: `${level}점`,
}))

/**
 * 통증 정도 — 0~5 숫자 버튼 6개를 한 줄로, h-11 rounded-control. 새 기록은 0이 선택된 상태로 시작한다.
 * 0~5 척도 이전에 6 이상으로 저장된 기록을 고칠 때는 버튼이 선택되지 않고 "이전 기록 값"으로 보여준다.
 * 숫자 척도(NumberScale) — 선택은 하늘 규칙. 빨강은 혈변 전용이라 통증 정도는 숫자 + 문구로만 알린다.
 */
export function PainScale({ value, onChange }: PainScaleProps) {
  const titleId = useId()
  const info = value === null ? null : painLevelInfo(value)

  return (
    <div className="flex flex-col gap-2">
      <div className="flex items-baseline justify-between">
        <span id={titleId} className="text-body font-bold">
          통증 정도
        </span>
        <span className="text-label font-semibold text-gray-700 tabular-nums" aria-live="polite">
          {info && value !== null && value > PAIN_MAX ? (
            <span className="font-medium text-gray-500">이전 기록 값 {value} (0~5 척도 전)</span>
          ) : info ? (
            <>
              <span className="text-section font-bold text-ink">{value}</span> / {PAIN_MAX} · {info.label}
            </>
          ) : (
            <span className="font-medium text-gray-500">아직 고르지 않았어요</span>
          )}
        </span>
      </div>
      <NumberScale
        options={OPTIONS}
        value={value}
        onChange={(level) => level !== null && onChange(level)}
        labelledBy={titleId}
      />
      <div className="flex justify-between text-caption text-gray-500">
        <span>0 없음</span>
        <span>{PAIN_MAX} 매우 심함</span>
      </div>
    </div>
  )
}
