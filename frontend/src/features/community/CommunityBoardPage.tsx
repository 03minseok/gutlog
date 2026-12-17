import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate, useNavigate, useParams, useSearchParams } from 'react-router'
import { communityApi, type BoardType, type PostList, type PostSummary } from '../../api/community'
import { isNotFound, messageOf } from '../../api/types'
import { EmptyState } from '../../components/EmptyState'
import { ErrorRow } from '../../components/ErrorRow'
import { Icon } from '../../components/Icon'
import { NotFoundView } from '../../components/NotFoundView'
import { Pagination } from '../../components/Pagination'
import { SkeletonCards } from '../../components/Skeleton'
import { StatusChip } from '../../components/StatusChip'
import { PageHeader } from '../../components/headers'
import { TextLink } from '../../components/TextLink'
import { AuthorLine } from './AuthorLine'
import type { PostFormLinkState } from './CommunityPostFormPage'
import { BOARD_INFO, COMMUNITY_PATH, communityNewPostPath, communityPostPath, isBoardType, POSTS_PAGE_SIZE } from './constants'
import { formatListTime, parsePage } from './format'
import { useRefetchOnVisible } from './useRefetchOnVisible'

type Result = { status: 'ready'; list: PostList } | { status: 'notFound' } | { status: 'error'; message: string }

/** 상세 화면이 "뒤로"를 누르면 history로 이 목록(보던 페이지)에 돌아오게 알려 준다. */
export interface PostLinkState {
  fromList: true
}

/**
 * 게시판 하나의 글 목록 (/community/:board?page=N). 최신순 20개씩, 아래 페이지 번호 줄 (design.md 5.2).
 * - 페이지는 주소(page)에 둬서 상세에서 돌아와도 보던 페이지가 그대로다. 페이지를 바꾸면 맨 위로 올린다.
 * - 보던 페이지가 글 삭제로 비면(마지막 페이지보다 큰 page) 마지막 페이지로 옮긴다.
 * - 읽을 수 없는 게시판(주소로 들어온 경우)은 서버가 404를 준다 → 안내 후 게시판 선택으로.
 * - 숨겨진 내 글은 나에게만 "숨김" 칩과 함께 보인다. 앱으로 돌아오면 목록을 다시 받는다.
 */
export function CommunityBoardPage() {
  const { board } = useParams()
  if (!isBoardType(board)) return <Navigate to={COMMUNITY_PATH} replace />
  // 게시판이 바뀌면 상태를 새로 시작한다.
  return <BoardPosts key={board} board={board} />
}

function BoardPosts({ board }: { board: BoardType }) {
  const navigate = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parsePage(searchParams.get('page'))
  const [reloadKey, setReloadKey] = useState(0)
  // 어느 페이지의 결과인지 함께 둬서, 페이지를 바꾸면 받는 동안 "불러오는 중"을 보여준다.
  // 같은 페이지를 다시 받을 때(앱 복귀, 다시 시도)는 이전 결과를 그대로 둔다.
  const [result, setResult] = useState<{ page: number; value: Result } | null>(null)

  useEffect(() => {
    let cancelled = false
    communityApi
      .listPosts(board, page, POSTS_PAGE_SIZE)
      .then((list) => !cancelled && setResult({ page, value: { status: 'ready', list } }))
      .catch(
        (err) =>
          !cancelled &&
          setResult({
            page,
            value: isNotFound(err) ? { status: 'notFound' } : { status: 'error', message: messageOf(err, '글을 불러오지 못했어요') },
          }),
      )
    return () => {
      cancelled = true
    }
  }, [board, page, reloadKey])

  const refetch = useCallback(() => setReloadKey((k) => k + 1), [])
  useRefetchOnVisible(refetch)

  // 글쓰기 버튼: 게시판 목록의 canWrite가 true일 때만 (정보 게시판은 관리자만). 받기 전·실패하면 버튼 없음.
  const [canWrite, setCanWrite] = useState(false)
  useEffect(() => {
    let cancelled = false
    communityApi
      .listBoards()
      .then((boards) => !cancelled && setCanWrite(boards.some((b) => b.board === board && b.canWrite)))
      .catch(() => {})
    return () => {
      cancelled = true
    }
  }, [board])

  const current = result?.page === page ? result.value : null

  // 마지막 페이지보다 큰 page(글이 지워져 페이지가 줄었거나 주소로 들어온 경우)는 마지막 페이지로 옮긴다.
  const lastPage = current?.status === 'ready' ? current.list.totalPages : null
  useEffect(() => {
    if (lastPage === null || page <= Math.max(1, lastPage)) return
    setSearchParams(lastPage > 1 ? { page: String(lastPage) } : {}, { replace: true })
  }, [lastPage, page, setSearchParams])

  function goToPage(next: number) {
    setSearchParams(next > 1 ? { page: String(next) } : {})
    window.scrollTo(0, 0)
  }

  const { label } = BOARD_INFO[board]
  const writeState: PostFormLinkState = { fromList: true }
  const header = (
    <PageHeader
      title={label}
      onBack={COMMUNITY_PATH}
      backLabel="게시판 목록으로 돌아가기"
      action={
        canWrite &&
        current?.status !== 'notFound' && (
          <TextLink kind="add" to={communityNewPostPath(board)} state={writeState} ariaLabel={`${label}에 글쓰기`}>
            글쓰기
          </TextLink>
        )
      }
    />
  )

  if (current?.status === 'notFound') {
    return (
      <>
        {header}
        <NotFoundView
          title="게시판을 찾을 수 없어요"
          description="볼 수 없는 게시판이에요."
          backLabel="게시판 목록으로"
          onBack={() => navigate(COMMUNITY_PATH, { replace: true })}
        />
      </>
    )
  }

  return (
    <>
      {header}
      <div className="flex flex-col gap-3 px-4 pt-1 pb-6">
        {current === null && <SkeletonCards count={5} height="h-18" />}
        {current?.status === 'error' && <ErrorRow message={current.message} onRetry={refetch} />}
        {current?.status === 'ready' &&
          (current.list.totalCount === 0 ? (
            <EmptyState message="아직 글이 없어요" />
          ) : (
            <>
              <p className="px-1 text-label text-gray-500 tabular-nums">글 {current.list.totalCount}개</p>
              {current.list.posts.length > 0 && (
                <ul aria-label={`${label} 글 목록`} className="flex flex-col divide-y divide-gray-200 overflow-hidden rounded-card border border-gray-200 bg-white">
                  {current.list.posts.map((post) => (
                    <PostRow key={post.id} post={post} />
                  ))}
                </ul>
              )}
              <Pagination page={page} totalPages={current.list.totalPages} onChange={goToPage} />
            </>
          ))}
      </div>
    </>
  )
}

/** 글 한 줄: (숨김 칩) 제목 15/600 두 줄까지 → 작성자 줄 + 오른쪽 댓글 수. 줄 전체가 상세 링크 */
function PostRow({ post }: { post: PostSummary }) {
  const state: PostLinkState = { fromList: true }
  return (
    <li>
      <Link
        to={communityPostPath(post.id)}
        state={state}
        className="flex flex-col gap-1.5 px-4 py-3 hover:bg-gray-50 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-sky-700"
      >
        <span className="flex items-start gap-1.5">
          {post.hidden && (
            <StatusChip icon="visibility_off">숨김</StatusChip>
          )}
          <span className="line-clamp-2 min-w-0 text-body font-semibold break-words text-ink">{post.title}</span>
        </span>
        <AuthorLine
          author={post.author}
          time={formatListTime(post.createdAt)}
          edited={post.edited}
          trailing={
            <span className="flex items-center gap-0.5 tabular-nums">
              <Icon name="chat_bubble" size={14} />
              <span className="sr-only">댓글</span>
              {post.commentCount}
              <span className="sr-only">개</span>
            </span>
          }
        />
      </Link>
    </li>
  )
}
