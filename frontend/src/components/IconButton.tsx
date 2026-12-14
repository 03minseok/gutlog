import type { ButtonHTMLAttributes, Ref } from 'react'
import { Icon } from './Icon'

interface IconButtonProps extends Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'children'> {
  icon: string
  /** 화면 낭독기 이름 (아이콘만 있으므로 꼭 준다) */
  label: string
  size?: number
  ref?: Ref<HTMLButtonElement>
}

/** 아이콘만 있는 44×44 버튼(뒤로·닫기·지우기). hover gray-100 면, focus-ring. */
export function IconButton({ icon, label, size = 22, type = 'button', className = 'text-ink', ...rest }: IconButtonProps) {
  return (
    <button
      type={type}
      aria-label={label}
      className={`flex h-11 w-11 flex-none items-center justify-center rounded-control hover:bg-gray-100 focus-ring disabled:text-gray-400 disabled:hover:bg-transparent ${className}`}
      {...rest}
    >
      <Icon name={icon} size={size} />
    </button>
  )
}
