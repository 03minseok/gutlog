import type { ReactNode } from 'react'
import { Icon } from './Icon'
import { controlBox } from './controlBox'

interface PickerFieldProps {
  /** 왼쪽 아이콘 (18 gray-500). 없으면 글자만 가운데 */
  icon?: string
  /** 칸에 보여줄 글자 ("10월 13일 (화)", "13:18") */
  display: string
  /** 아직 고르지 않았으면 true — 글자를 gray-500으로 */
  placeholder?: boolean
  /** 오른쪽 ⌄ (목록에서 고르는 칸) */
  chevron?: boolean
  invalid?: boolean
  className?: string
  /** 칸 전체를 덮는 투명한 네이티브 선택기 (<input type="date"> · <select> 등, className="picker-input absolute inset-0 …") */
  children: ReactNode
}

/**
 * 날짜·시간처럼 네이티브 선택기로 고르는 칸. InputBox와 같은 틀(h-12, 1.5px gray-400, radius 12).
 * 화면에는 앱의 형식으로 글자를 보여주고, 투명한 선택기가 칸 전체를 덮어 입력을 받는다.
 */
export function PickerField({ icon, display, placeholder = false, chevron = false, invalid = false, className = '', children }: PickerFieldProps) {
  return (
    <label className={`relative flex h-12 min-w-0 cursor-pointer items-center gap-2 px-3 ${icon ? '' : 'justify-center'} ${controlBox(invalid)} ${className}`}>
      {icon && <Icon name={icon} size={18} className="flex-none text-gray-500" />}
      <span aria-hidden="true" className={`truncate text-body font-semibold tabular-nums ${placeholder ? 'text-gray-500' : 'text-ink'}`}>
        {display}
      </span>
      {chevron && <Icon name="expand_more" size={18} className="flex-none text-gray-500" />}
      {children}
    </label>
  )
}
