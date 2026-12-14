import type { ReactNode } from 'react'
import { FieldHint } from './FieldHint'

/**
 * 눈에 띄어야 하는 요청 오류(로그인 실패, 초대 코드 오류, 저장 실패 등).
 * 1px error-border + error-bg 상자 안에 FieldHint(error). 빨강은 쓰지 않는다.
 */
export function NoticeBox({ children }: { children: ReactNode }) {
  return (
    <div className="rounded-control border border-error-border bg-error-bg px-3 py-2.5">
      <FieldHint tone="error">{children}</FieldHint>
    </div>
  )
}
