import type { ReactNode } from 'react'
import { Icon } from './Icon'
import { controlBox } from './controlBox'

interface StepperProps {
  decLabel: string
  incLabel: string
  onDec: () => void
  onInc: () => void
  /** 끝값이면 true — 아이콘이 gray-400이 되고 누를 수 없다 */
  decDisabled?: boolean
  incDisabled?: boolean
  invalid?: boolean
  className?: string
  /** 가운데 값. 식사 시간·수면 시간은 네이티브 선택기를 겹친 글자, 복용량은 직접 입력 */
  children: ReactNode
}

/**
 * ± 스테퍼: 48px 입력칸 하나(InputBox와 같은 틀) 안 양쪽에 − / ＋ 아이콘 버튼(44×44), 가운데 값.
 * 칸 하나 = 값 하나로 읽혀서 입력칸과 같은 focus·오류 규칙을 그대로 쓴다.
 */
export function Stepper({ decLabel, incLabel, onDec, onInc, decDisabled = false, incDisabled = false, invalid = false, className = '', children }: StepperProps) {
  return (
    <div className={`flex h-12 min-w-0 items-center px-0.5 ${controlBox(invalid)} ${className}`}>
      <StepIcon icon="remove" label={decLabel} disabled={decDisabled} onClick={onDec} />
      <div className="relative flex h-full min-w-0 flex-1 items-center justify-center gap-1">{children}</div>
      <StepIcon icon="add" label={incLabel} disabled={incDisabled} onClick={onInc} />
    </div>
  )
}

function StepIcon({ icon, label, disabled, onClick }: { icon: string; label: string; disabled: boolean; onClick: () => void }) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      aria-label={label}
      className="flex h-11 w-11 flex-none items-center justify-center rounded-control text-gray-700 focus-ring disabled:text-gray-400"
    >
      <Icon name={icon} size={20} />
    </button>
  )
}
