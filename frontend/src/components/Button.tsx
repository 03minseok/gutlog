import type { ComponentProps } from 'react'

type Variant = 'primary' | 'outline' | 'secondary' | 'destructive'

// React 19: ref도 일반 prop으로 전달된다.
interface ButtonProps extends ComponentProps<'button'> {
  variant?: Variant
  /** md: 48(주요 버튼) · sm: 44(입력칸 옆 "중복 확인"처럼 줄 안에 들어가는 버튼) */
  size?: 'md' | 'sm'
}

const DISABLED = 'disabled:bg-gray-200 disabled:text-gray-500'

const VARIANT: Record<Variant, string> = {
  // rounded-control 16/600, 먹색. hover ink-hover, pressed ink-pressed. 비활성: gray-200 / gray-500
  primary: `w-full rounded-control bg-ink text-section font-semibold text-white hover:bg-ink-hover active:bg-ink-pressed ${DISABLED}`,
  // 1.5px gray-400 테두리, hover 시 ink
  outline:
    'flex-none rounded-control border-control border-gray-400 bg-white px-4 text-body font-semibold text-ink ' +
    'hover:border-ink disabled:text-gray-500 disabled:hover:border-gray-400',
  // 확인창의 취소 등 보조 동작
  secondary: `w-full rounded-control bg-gray-100 text-section font-semibold text-gray-700 hover:bg-gray-200 ${DISABLED}`,
  // 삭제처럼 되돌릴 수 없는 동작. 빨강은 혈변 전용이라 쓰지 않고, 아이콘·문구·확인창으로 구분한다.
  destructive: `flex w-full items-center justify-center gap-1.5 rounded-control bg-ink text-section font-semibold text-white hover:bg-ink-hover active:bg-ink-pressed ${DISABLED}`,
}

export function Button({ variant = 'primary', size = 'md', type = 'button', className = '', ...rest }: ButtonProps) {
  return (
    <button
      type={type}
      className={`transition-colors focus-ring ${size === 'sm' ? 'h-11' : 'h-12'} ${VARIANT[variant]} ${className}`}
      {...rest}
    />
  )
}
