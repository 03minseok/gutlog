import type { BoardType, ReportReason } from '../../api/community'

/** 커뮤니티 게시판 선택 화면. 환자와 연결되지 않은 보호자도 들어온다(Q6). */
export const COMMUNITY_PATH = '/community'

/** 게시판 하나의 글 목록 화면 */
export const communityBoardPath = (board: BoardType) => `${COMMUNITY_PATH}/${board}`

/** 글 상세 화면 */
export const communityPostPath = (postId: number) => `${COMMUNITY_PATH}/posts/${postId}`

/** 게시판 글 목록 한 페이지의 글 수 (서버 기본값과 같다) */
export const POSTS_PAGE_SIZE = 20

/** 게시판 표시 이름과 아이콘 (design.md 2장 enum) */
export const BOARD_INFO: Record<BoardType, { label: string; icon: string }> = {
  FREE: { label: '자유게시판', icon: 'chat' },
  PATIENT: { label: '환자 게시판', icon: 'group' },
  GUARDIAN: { label: '보호자 게시판', icon: 'supervisor_account' },
  INFO: { label: '정보 게시판', icon: 'menu_book' },
  QUESTION: { label: '질문 게시판', icon: 'help' },
}

const BOARD_TYPES = Object.keys(BOARD_INFO) as BoardType[]

/** 주소의 게시판 값이 올바른지 (대문자 enum 값 그대로) */
export function isBoardType(value: string | undefined): value is BoardType {
  return value !== undefined && (BOARD_TYPES as string[]).includes(value)
}

/** 글쓰기 화면 */
export const communityNewPostPath = (board: BoardType) => `${communityBoardPath(board)}/new`

/** 글 수정 화면 */
export const communityEditPostPath = (postId: number) => `${communityPostPath(postId)}/edit`

/** 글 길이 — 서버 PostCreateRequest·PostUpdateRequest와 같다. 앞뒤 공백을 지운 뒤 UTF-16 글자 수로 센다(서버도 같다). */
export const POST_RULES = {
  title: { max: 100, name: '제목' },
  content: { max: 5000, name: '내용' },
} as const

/** 댓글 길이 — 서버 CommentCreateRequest·CommentUpdateRequest와 같다 (1~1000자, 앞뒤 공백을 지운 뒤, D3) */
export const COMMENT_MAX = 1000

/** 신고 사유 (design.md 2장 enum ReportReason). "기타"일 때만 상세를 받는다 (D11). */
export const REPORT_REASONS: readonly { value: ReportReason; title: string }[] = [
  { value: 'ABUSE', title: '욕설·비방' },
  { value: 'SPAM', title: '광고·도배' },
  { value: 'MISINFORMATION', title: '잘못된 의료정보' },
  { value: 'PRIVACY', title: '개인정보 노출' },
  { value: 'OTHER', title: '기타' },
]

/** 신고 상세 길이 — 서버 ReportCreateRequest와 같다 (기타일 때 1~200자) */
export const REPORT_DETAIL_MAX = 200
