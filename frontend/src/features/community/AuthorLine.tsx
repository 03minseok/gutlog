import type { ReactNode } from 'react'
import type { CommunityAuthor } from '../../api/community'
import { Icon } from '../../components/Icon'

/**
 * 작성자 역할 배지 (design.md 4.3). rounded-full px-2 py-0.5 13/600.
 * - 관리자(admin): 역할 대신 "관리자" — sky-100 면 + sky-800 + `verified` 14 FILL
 * - 환자·보호자: gray-100 면 + gray-700
 * - 기타(OTHER): 배지 없음
 */
export function RoleBadge({ author }: { author: CommunityAuthor }) {
  const base = 'inline-flex flex-none items-center gap-0.5 rounded-full px-2 py-0.5 text-label font-semibold whitespace-nowrap'
  if (author.admin) {
    return (
      <span className={`${base} bg-sky-100 text-sky-800`}>
        <Icon name="verified" size={14} filled />
        관리자
      </span>
    )
  }
  if (author.role === 'PATIENT') return <span className={`${base} bg-gray-100 text-gray-700`}>환자</span>
  if (author.role === 'GUARDIAN') return <span className={`${base} bg-gray-100 text-gray-700`}>보호자</span>
  return null
}

interface AuthorLineProps {
  author: CommunityAuthor
  /** 작성 시각 글자 */
  time: string
  edited: boolean
  /** 오른쪽 끝 (목록의 댓글 수) */
  trailing?: ReactNode
}

/** 작성자 줄: 닉네임 13/600 gray-700 + 역할 배지 + 시각 · "수정됨"(13 gray-500) + 오른쪽 끝 */
export function AuthorLine({ author, time, edited, trailing }: AuthorLineProps) {
  return (
    <span className="flex min-w-0 items-center gap-1.5 text-label text-gray-500">
      <span className="min-w-0 truncate font-semibold text-gray-700">{author.nickname}</span>
      <RoleBadge author={author} />
      <span className="flex-none tabular-nums">{time}</span>
      {edited && <span className="flex-none">· 수정됨</span>}
      {trailing && <span className="ml-auto flex flex-none items-center">{trailing}</span>}
    </span>
  )
}
