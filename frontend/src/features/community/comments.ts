import type { CommunityComment } from '../../api/community'

/** 자리만 남은 댓글(지워졌거나 남이 숨긴 최상위 댓글 중 보이는 답글이 있는 것). content·author가 null이다 (design.md 4.2) */
export const isPlaceholder = (comment: CommunityComment) => comment.content === null || comment.author === null

/**
 * 화면의 댓글 수. 글 목록의 commentCount와 같은 기준으로 센다:
 * 내용이 보이고 숨겨지지 않은 댓글과 답글 (자리만 남은 댓글, 숨겨진 내 댓글은 세지 않는다, D6).
 */
export function countVisible(comments: CommunityComment[]): number {
  let count = 0
  for (const comment of comments) {
    if (!isPlaceholder(comment) && !comment.hidden) count += 1
    count += countVisible(comment.replies)
  }
  return count
}
