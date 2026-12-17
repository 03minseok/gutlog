import { POST_RULES } from './constants'

export interface PostFormValues {
  title: string
  content: string
}

type FieldName = keyof typeof POST_RULES

/** 길이를 넘었을 때 칸 아래 안내. 넘지 않았으면 null */
export function overLimitMessage(field: FieldName, value: string): string | null {
  const { max, name } = POST_RULES[field]
  const length = value.trim().length
  return length > max ? `${name}은 ${max}자 이하로 입력해 주세요 (${length - max}자 초과)` : null
}

/** 칸 아래 "n자 남음". 넘었으면 안내 문구가 대신하므로 undefined */
export function remainingOf(field: FieldName, value: string): number | undefined {
  const left = POST_RULES[field].max - value.trim().length
  return left >= 0 ? left : undefined
}

/** 저장할 수 없을 때 버튼 문구 (화면 순서대로 첫 번째 문제). 저장할 수 있으면 null */
export function blockedLabel(values: PostFormValues): string | null {
  for (const field of ['title', 'content'] as const) {
    const { max, name } = POST_RULES[field]
    const length = values[field].trim().length
    if (length === 0) return `${name}을 입력하세요`
    if (length > max) return `${name}을 ${max}자 이하로 줄여 주세요`
  }
  return null
}
