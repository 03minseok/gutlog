import { useState, type InputHTMLAttributes, type ReactNode, type TextareaHTMLAttributes } from 'react'
import { controlBox } from './controlBox'
import { useFieldContext } from './fieldContext'
import { Icon } from './Icon'

interface InputBoxProps extends InputHTMLAttributes<HTMLInputElement> {
  /** 왼쪽 아이콘 이름 (20 gray-500) — 음식 검색·약 검색 */
  lead?: string
  /** 오른쪽 단위 글자 (15 gray-500) — "일마다", "정" */
  unit?: string
  /** 오른쪽 44px 버튼 자리 — 검색어 지우기 등. type="password"면 보기 토글이 자동으로 들어간다. */
  trail?: ReactNode
  invalid?: boolean
  /** 바깥 틀(칸)에 붙일 클래스. 안쪽 <input>에는 inputClassName */
  className?: string
  inputClassName?: string
}

/** h-12 입력칸 하나 + 붙이는 조각(lead · unit · trail). Field 안에 두면 라벨·힌트와 이어진다. */
export function InputBox({ lead, unit, trail, invalid = false, type = 'text', className = '', inputClassName = '', id, ...rest }: InputBoxProps) {
  const field = useFieldContext()
  const [visible, setVisible] = useState(false)
  const isPassword = type === 'password'
  const trailing =
    trail ??
    (isPassword && (
      <button
        type="button"
        onClick={() => setVisible((v) => !v)}
        aria-label={visible ? '비밀번호 숨기기' : '비밀번호 보기'}
        aria-pressed={visible}
        className="flex h-11 w-11 flex-none items-center justify-center rounded-control text-gray-500 focus-ring"
      >
        <Icon name={visible ? 'visibility_off' : 'visibility'} size={20} />
      </button>
    ))

  return (
    <div className={`flex h-12 min-w-0 items-center ${controlBox(invalid)} ${lead ? 'pl-3' : 'pl-3.5'} ${trailing ? 'pr-0.5' : 'pr-3.5'} ${className}`}>
      {lead && <Icon name={lead} size={20} className="mr-2 flex-none text-gray-500" />}
      <input
        id={id ?? field?.inputId}
        type={isPassword && visible ? 'text' : type}
        aria-invalid={invalid || undefined}
        aria-describedby={field?.describedBy}
        className={`h-full w-full min-w-0 flex-1 bg-transparent text-body text-ink outline-none ${inputClassName}`}
        {...rest}
      />
      {unit && <span className="ml-2 flex-none text-body text-gray-500">{unit}</span>}
      {trailing}
    </div>
  )
}

interface TextAreaProps extends TextareaHTMLAttributes<HTMLTextAreaElement> {
  invalid?: boolean
}

/** 여러 줄 입력(메모). InputBox와 같은 테두리·focus 규칙. */
export function TextArea({ invalid = false, className = '', id, ...rest }: TextAreaProps) {
  const field = useFieldContext()
  return (
    <textarea
      id={id ?? field?.inputId}
      aria-invalid={invalid || undefined}
      aria-describedby={field?.describedBy}
      className={`resize-none px-3.5 py-3 text-body text-ink outline-none ${controlBox(invalid)} ${className}`}
      {...rest}
    />
  )
}
