import { useId, type ReactNode } from 'react'
import { FieldContext, type FieldContextValue } from './fieldContext'

interface FieldProps {
  label: ReactNode
  /**
   * 라벨 두 가지.
   * - label: 계정·설정 폼 — 13/600 gray-700, 라벨과 칸 사이 6
   * - question: 기록 입력 화면의 질문 — 15/700, 사이 8
   */
  kind?: 'label' | 'question'
  /** 라벨 옆에 "선택" (caption gray-500) */
  optional?: boolean
  /** 칸 아래 안내 (FieldHint) */
  hint?: ReactNode
  /** 칸 아래 오른쪽 "n자 남음" */
  remaining?: number
  /**
   * 입력칸 하나가 아니라 버튼 묶음(척도·스테퍼 등)일 때. 라벨을 <span>으로 두고 묶음에 role="group"을 붙인다.
   * 안쪽 컨트롤은 useFieldContext().labelId로 이름을 받는다.
   */
  group?: boolean
  className?: string
  children: ReactNode
}

/** 라벨 · 컨트롤 · 힌트 · 남은 글자를 한 묶음으로. 안쪽 InputBox·TextArea는 id를 따로 주지 않아도 라벨과 이어진다. */
export function Field({ label, kind = 'label', optional = false, hint, remaining, group = false, className = '', children }: FieldProps) {
  const baseId = useId()
  const hintId = `${baseId}-hint`
  const remainingId = `${baseId}-remaining`
  const describedBy = [hint && hintId, remaining !== undefined && remainingId].filter(Boolean).join(' ')
  const value: FieldContextValue = {
    inputId: `${baseId}-input`,
    labelId: `${baseId}-label`,
    describedBy: describedBy || undefined,
  }
  const labelClass = kind === 'question' ? 'text-body font-bold text-ink' : 'text-label font-semibold text-gray-700'
  const labelContent = (
    <>
      {label}
      {optional && <span className="ml-1 text-caption font-medium text-gray-500">선택</span>}
    </>
  )

  return (
    <FieldContext.Provider value={value}>
      <div
        role={group ? 'group' : undefined}
        aria-labelledby={group ? value.labelId : undefined}
        className={`flex flex-col ${kind === 'question' ? 'gap-2' : 'gap-1.5'} ${className}`}
      >
        {group ? (
          <span id={value.labelId} className={labelClass}>
            {labelContent}
          </span>
        ) : (
          <label id={value.labelId} htmlFor={value.inputId} className={labelClass}>
            {labelContent}
          </label>
        )}
        {children}
        {(hint || remaining !== undefined) && (
          <div className="flex items-start justify-between gap-3">
            {hint ? <div id={hintId}>{hint}</div> : <span />}
            {remaining !== undefined && (
              <span id={remainingId} className="ml-auto flex-none text-caption font-medium text-gray-500 tabular-nums">
                {remaining}자 남음
              </span>
            )}
          </div>
        )}
      </div>
    </FieldContext.Provider>
  )
}
