import { createContext, useContext } from 'react'

export interface FieldContextValue {
  /** 안쪽 입력(InputBox·TextArea)의 id */
  inputId: string
  labelId: string
  /** 힌트·남은 글자가 있으면 그 id들 (aria-describedby) */
  describedBy: string | undefined
}

export const FieldContext = createContext<FieldContextValue | null>(null)

/** Field 안의 InputBox·TextArea가 라벨·힌트와 이어지도록 id를 받는다. Field 밖이면 null. */
export function useFieldContext() {
  return useContext(FieldContext)
}
