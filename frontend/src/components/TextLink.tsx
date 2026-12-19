import type { ReactNode } from 'react'
import { Link, type LinkProps } from 'react-router'
import { Icon } from './Icon'

type Kind = 'go' | 'add' | 'sheet'

interface TextLinkProps {
  /**
   * go: 이동 링크 — 글자 + ›  ("전체 보기 ›")
   * add: 추가 링크 — ＋ + 글자  ("＋ 추가", aria-label은 "식사 추가"처럼 종류를 붙인다)
   * sheet: 시트 열기 — 이동 링크와 같은 모양 ("내 약 관리 ›")
   */
  kind: Kind
  children: ReactNode
  /** 링크 주소. 없으면 버튼(onClick) */
  to?: string
  state?: LinkProps['state']
  replace?: boolean
  onClick?: () => void
  ariaLabel?: string
  haspopup?: 'dialog'
  className?: string
}

/** 글자 링크 3종: 13/600 sky-700, 높이 44, hover 배경 없음. */
export function TextLink({ kind, children, to, state, replace, onClick, ariaLabel, haspopup, className = '' }: TextLinkProps) {
  const style = `-mr-1 flex h-11 flex-none items-center gap-0.5 rounded-control px-2 text-label font-semibold text-sky-700 hover:text-sky-800 focus-ring ${className}`
  const content = (
    <>
      {kind === 'add' && <Icon name="add" size={18} />}
      {children}
      {kind !== 'add' && <Icon name="chevron_right" size={18} className="-mr-1" />}
    </>
  )
  if (to !== undefined) {
    return (
      <Link to={to} state={state} replace={replace} aria-label={ariaLabel} className={style}>
        {content}
      </Link>
    )
  }
  return (
    <button type="button" onClick={onClick} aria-label={ariaLabel} aria-haspopup={haspopup} className={style}>
      {content}
    </button>
  )
}
