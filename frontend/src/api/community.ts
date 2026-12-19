import { api, unwrap } from './client'
import type { ApiResponse } from './types'
import type { Role } from './user'

// 백엔드 enum(BoardType, ReportTargetType, ReportReason, AdminReportView)과 같은 값

/** 게시판. 이 순서가 게시판 목록 API의 순서다. (design.md 5.1) */
export type BoardType = 'FREE' | 'PATIENT' | 'GUARDIAN' | 'INFO' | 'QUESTION'
export type ReportTargetType = 'POST' | 'COMMENT'
export type ReportReason = 'ABUSE' | 'SPAM' | 'MISINFORMATION' | 'PRIVACY' | 'OTHER'
/** 관리자 신고 목록 종류. PENDING: 처리 대기 신고가 있는 대상, HIDDEN: 지금 숨겨진 대상 */
export type AdminReportView = 'PENDING' | 'HIDDEN'

/** 내가 읽을 수 있는 게시판 한 줄. 읽을 수 없는 게시판은 목록에 없다. */
export interface Board {
  board: BoardType
  canWrite: boolean
}

/**
 * 글·댓글 작성자. 닉네임·역할·관리자 여부만 온다(질환 종류·사용자 id는 없다).
 * admin이 true면 역할 배지 대신 "관리자", OTHER는 배지가 없다. (design.md 4.3)
 */
export interface CommunityAuthor {
  nickname: string
  role: Role
  admin: boolean
}

/** 글 목록의 한 줄. 본문은 없다. hidden: true인 글은 작성자의 목록에만 온다. */
export interface PostSummary {
  id: number
  board: BoardType
  title: string
  author: CommunityAuthor
  /** 내가 쓴 글인지 */
  mine: boolean
  hidden: boolean
  edited: boolean
  /** 보이는 댓글과 답글 수 (삭제·숨김 제외) */
  commentCount: number
  /** 'yyyy-MM-ddTHH:mm:ss' */
  createdAt: string
}

/** 글 목록 한 페이지. page는 1부터, 글이 없으면 totalPages 0. 마지막 페이지보다 큰 page는 posts가 빈 배열이다. */
export interface PostList {
  posts: PostSummary[]
  page: number
  size: number
  totalCount: number
  totalPages: number
}

/** 글 상세 */
export interface PostDetail {
  id: number
  board: BoardType
  title: string
  content: string
  author: CommunityAuthor
  mine: boolean
  hidden: boolean
  edited: boolean
  /** 'yyyy-MM-ddTHH:mm:ss'. 수정한 적 없으면 null */
  editedAt: string | null
  /** 'yyyy-MM-ddTHH:mm:ss' */
  createdAt: string
}

/** 글쓰기. 제목 1~100자, 본문 1~5000자 (서버가 앞뒤 공백을 지운 뒤 검사) */
export interface PostCreateRequest {
  board: BoardType
  title: string
  content: string
}

/** 글 수정. 전체 교체이며 게시판은 바꿀 수 없다. */
export interface PostUpdateRequest {
  title: string
  content: string
}

/**
 * 댓글 한 개. 최상위 댓글은 replies에 답글을 오래된 순으로 담고, 답글의 replies는 늘 빈 배열이다.
 * 자리만 남은 댓글(deleted면 "삭제된 댓글", 남이 숨긴 것이면 hidden)은 content·author가 null이다. (design.md 4.2)
 */
export interface CommunityComment {
  id: number
  author: CommunityAuthor | null
  mine: boolean
  content: string | null
  deleted: boolean
  hidden: boolean
  edited: boolean
  /** 'yyyy-MM-ddTHH:mm:ss' */
  createdAt: string
  replies: CommunityComment[]
}

/** 댓글·답글 작성. 1~1000자. parentId는 답글일 때만(최상위 댓글의 id) */
export interface CommentCreateRequest {
  content: string
  parentId?: number
}

/** 신고. detail은 reason이 OTHER일 때만 보낸다(1~200자, 필수). */
export interface ReportCreateRequest {
  targetType: ReportTargetType
  targetId: number
  reason: ReportReason
  detail?: string
}

/**
 * 관리자 신고 목록의 한 줄 (대상별로 묶음). 관리자는 숨기거나 지운 대상의 내용도 본다.
 * title은 글일 때만 있고, postId·board는 댓글이면 그 댓글이 달린 글의 값이다.
 * pendingCount는 처리 대기 신고 수, reasonCounts·otherDetails·lastReportedAt은 기각되지 않은 신고로 만든다.
 */
export interface AdminReportTarget {
  targetType: ReportTargetType
  targetId: number
  postId: number
  board: BoardType
  title: string | null
  content: string
  author: CommunityAuthor
  hidden: boolean
  deleted: boolean
  pendingCount: number
  /** 사유 5개가 0건까지 모두 들어 있다. */
  reasonCounts: Record<ReportReason, number>
  /** 기타 사유의 상세 내용, 오래된 순 */
  otherDetails: string[]
  /** 'yyyy-MM-ddTHH:mm:ss' */
  lastReportedAt: string
}

/**
 * /api/community — 로그인한 누구나 (환자와 연결되지 않은 보호자 포함).
 * 읽을 수 없는 게시판, 남의 숨긴 글, 삭제된 글·댓글은 모두 404다. 작성자가 아닌 사람의 수정·삭제도 404다.
 */
export const communityApi = {
  /** 내가 읽을 수 있는 게시판과 글쓰기 가능 여부 (FREE, PATIENT, GUARDIAN, INFO, QUESTION 순) */
  listBoards: () => unwrap(api.get<ApiResponse<Board[]>>('/community/boards')),

  /** 글 목록 (최신순). page 1 이상, size 1~50 (기본 20) */
  listPosts: (board: BoardType, page: number, size?: number) =>
    unwrap(api.get<ApiResponse<PostList>>('/community/posts', { params: { board, page, size } })),

  getPost: (postId: number) => unwrap(api.get<ApiResponse<PostDetail>>(`/community/posts/${postId}`)),

  /** 글쓰기 권한이 없는 게시판이면 404 */
  createPost: (body: PostCreateRequest) => unwrap(api.post<ApiResponse<PostDetail>>('/community/posts', body)),

  /** 숨겨진 내 글이면 400 */
  updatePost: (postId: number, body: PostUpdateRequest) =>
    unwrap(api.put<ApiResponse<PostDetail>>(`/community/posts/${postId}`, body)),

  deletePost: (postId: number) => unwrap(api.delete<ApiResponse<null>>(`/community/posts/${postId}`)),

  /** 글의 댓글 전부 (페이지 없음) */
  listComments: (postId: number) => unwrap(api.get<ApiResponse<CommunityComment[]>>(`/community/posts/${postId}/comments`)),

  /** 답글에 답글을 달거나 숨겨진 내 글에 달면 400, 다른 글의 댓글·보이지 않는 댓글을 parentId로 넣으면 404 */
  createComment: (postId: number, body: CommentCreateRequest) =>
    unwrap(api.post<ApiResponse<CommunityComment>>(`/community/posts/${postId}/comments`, body)),

  updateComment: (commentId: number, content: string) =>
    unwrap(api.put<ApiResponse<CommunityComment>>(`/community/comments/${commentId}`, { content })),

  deleteComment: (commentId: number) => unwrap(api.delete<ApiResponse<null>>(`/community/comments/${commentId}`)),

  /** 같은 대상을 다시 신고하면 409, 내 글·댓글이면 400, 볼 수 없는 대상이면 404. 대기 신고가 3건이 되면 대상이 숨겨진다. */
  report: (body: ReportCreateRequest) => unwrap(api.post<ApiResponse<null>>('/community/reports', body)),
}

/** /api/admin/community/reports — 관리자만. 일반 사용자는 403(본문 없을 수 있음) */
export const adminCommunityApi = {
  listReports: (status: AdminReportView) =>
    unwrap(api.get<ApiResponse<AdminReportTarget[]>>('/admin/community/reports', { params: { status } })),

  /** 숨김 확정. 대기 신고가 없으면 404 */
  hide: (targetType: ReportTargetType, targetId: number) =>
    unwrap(api.patch<ApiResponse<null>>(`/admin/community/reports/${targetType}/${targetId}/hide`)),

  /** 기각 (숨김을 푼다). 대기 신고가 없으면 404 */
  dismiss: (targetType: ReportTargetType, targetId: number) =>
    unwrap(api.patch<ApiResponse<null>>(`/admin/community/reports/${targetType}/${targetId}/dismiss`)),

  /** 되살리기 (숨김을 풀고 기각되지 않은 신고를 모두 기각). 숨겨지지 않은 대상이면 404 */
  restore: (targetType: ReportTargetType, targetId: number) =>
    unwrap(api.patch<ApiResponse<null>>(`/admin/community/reports/${targetType}/${targetId}/restore`)),
}
