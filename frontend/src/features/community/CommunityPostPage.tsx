import { useCallback, useEffect, useState } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router'
import { communityApi, type BoardType, type PostDetail } from '../../api/community'
import { isNotFound, messageOf } from '../../api/types'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ErrorRow } from '../../components/ErrorRow'
import { FieldHint } from '../../components/FieldHint'
import { Icon } from '../../components/Icon'
import { IconButton } from '../../components/IconButton'
import { NotFoundView } from '../../components/NotFoundView'
import { SkeletonCards } from '../../components/Skeleton'
import { useToast } from '../../components/toast/ToastContext'
import { PageHeader } from '../../components/headers'
import { AuthorLine } from './AuthorLine'
import { CommentSection } from './CommentSection'
import { ReportSheet } from './ReportSheet'
import type { PostLinkState } from './CommunityBoardPage'
import type { PostFormLinkState } from './CommunityPostFormPage'
import { BOARD_INFO, COMMUNITY_PATH, communityBoardPath, communityEditPostPath } from './constants'
import { formatDetailTime } from './format'
import { useRefetchOnVisible } from './useRefetchOnVisible'

type Result = { status: 'ready'; post: PostDetail } | { status: 'notFound' } | { status: 'error'; message: string }

/** 마지막으로 받은 글의 게시판. 보던 글이 404가 돼도 그 게시판 목록으로 돌아가려고 남겨 둔다. */
type Loaded = { result: Result; board: BoardType | null }

/**
 * 글 상세 (/community/posts/:postId). 제목·작성자(닉네임·역할 배지·관리자)·작성 시각·"수정됨"·본문.
 * - 숨겨진 내 글이면 위에 "숨겨진 글" 안내를 둔다 (남에게는 404라 이 화면에 오지 않는다, design.md 4.1).
 * - 404(지워졌거나 숨겨졌거나 읽을 수 없는 게시판)는 안내 후 게시판 목록으로 돌아간다 (6.9).
 *   보던 중 지워지거나 숨겨진 것은 앱으로 돌아올 때 다시 받아 알아챈다.
 * - 내 글이면 헤더 오른쪽에 수정·삭제(확인창). 숨겨진 내 글은 삭제만 (D8).
 * - 남의 글이면 헤더 오른쪽에 신고(시트). 접수되면 글을 다시 받는다 (이 신고로 숨겨졌으면 404 → 찾을 수 없음).
 * - 뒤로: 목록에서 왔으면 history로(보던 페이지 그대로), 주소로 바로 왔으면 그 글의 게시판 목록(모르면 게시판 선택)으로.
 */
export function CommunityPostPage() {
  const { postId: param } = useParams()
  const postId = param && /^\d{1,18}$/.test(param) ? Number(param) : null
  // 글이 바뀌면 상태를 새로 시작한다.
  return <PostView key={postId ?? 'invalid'} postId={postId} />
}

function PostView({ postId }: { postId: number | null }) {
  const navigate = useNavigate()
  const location = useLocation()
  const { showToast } = useToast()
  const fromList = (location.state as PostLinkState | null)?.fromList === true
  const [reloadKey, setReloadKey] = useState(0)
  const [loaded, setLoaded] = useState<Loaded | null>(postId === null ? { result: { status: 'notFound' }, board: null } : null)

  useEffect(() => {
    if (postId === null) return
    let cancelled = false
    communityApi
      .getPost(postId)
      .then((post) => !cancelled && setLoaded({ result: { status: 'ready', post }, board: post.board }))
      .catch(
        (err) =>
          !cancelled &&
          setLoaded((prev) => ({
            result: isNotFound(err) ? { status: 'notFound' } : { status: 'error', message: messageOf(err, '글을 불러오지 못했어요') },
            board: prev?.board ?? null,
          })),
      )
    return () => {
      cancelled = true
    }
  }, [postId, reloadKey])

  const [confirmOpen, setConfirmOpen] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const [actionError, setActionError] = useState<string | null>(null)
  const [reportOpen, setReportOpen] = useState(false)
  const closeReport = useCallback(() => setReportOpen(false), [])

  const refetch = useCallback(() => setReloadKey((k) => k + 1), [])
  useRefetchOnVisible(refetch)

  const result = loaded?.result ?? null
  const board = loaded?.board ?? null
  const post = result?.status === 'ready' ? result.post : null

  function goBack() {
    if (fromList) navigate(-1)
    else navigate(board ? communityBoardPath(board) : COMMUNITY_PATH, { replace: true })
  }

  async function handleDelete() {
    if (!post) return
    setDeleting(true)
    setActionError(null)
    try {
      await communityApi.deletePost(post.id)
      showToast('글을 삭제했어요')
      goBack()
    } catch (err) {
      setConfirmOpen(false)
      setDeleting(false)
      if (isNotFound(err)) setLoaded({ result: { status: 'notFound' }, board })
      else setActionError(messageOf(err, '삭제하지 못했어요. 다시 시도해 주세요.'))
    }
  }

  const editState: PostFormLinkState = { fromDetail: true }
  const actions = post && !post.mine ? (
    <IconButton icon="flag" label="글 신고" className="-mr-1 text-gray-700" onClick={() => setReportOpen(true)} aria-haspopup="dialog" />
  ) : post?.mine && (
    <div className="-mr-1 flex items-center">
      {!post.hidden && (
        <IconButton
          icon="edit"
          label="글 수정"
          className="text-gray-700"
          disabled={deleting}
          onClick={() => navigate(communityEditPostPath(post.id), { state: editState })}
        />
      )}
      <IconButton icon="delete" label="글 삭제" className="text-gray-700" disabled={deleting} onClick={() => setConfirmOpen(true)} />
    </div>
  )

  const header = (
    <PageHeader title={board ? BOARD_INFO[board].label : '게시글'} onBack={goBack} backLabel="글 목록으로 돌아가기" action={actions} />
  )

  if (result?.status === 'notFound') {
    return (
      <>
        {header}
        <NotFoundView title="글을 찾을 수 없어요" description="삭제되었거나 숨겨진 글이에요." backLabel="글 목록으로" onBack={goBack} />
      </>
    )
  }

  return (
    <>
      {header}
      <div className="flex flex-col gap-3 px-4 pt-1 pb-6">
        {result === null && <SkeletonCards count={1} height="h-40" />}
        {result?.status === 'error' && <ErrorRow message={result.message} onRetry={refetch} />}
        {actionError && <FieldHint tone="error">{actionError}</FieldHint>}
        {post && (
          <>
            {post.hidden && (
              <p className="flex items-start gap-1.5 rounded-control bg-gray-100 px-3 py-2.5 text-label text-gray-700">
                <Icon name="visibility_off" size={16} className="mt-0.5 flex-none" />
                <span>
                  <span className="font-semibold">숨겨진 글이에요.</span> 나에게만 보이고 다른 사람에게는 보이지 않아요. 고칠 수는
                  없고 삭제만 할 수 있어요.
                </span>
              </p>
            )}
            <article className="flex flex-col gap-3 rounded-card border border-gray-200 bg-white p-4">
              <header className="flex flex-col gap-2">
                <h2 className="text-heading font-bold break-words">{post.title}</h2>
                <AuthorLine author={post.author} time={formatDetailTime(post.createdAt)} edited={post.edited} />
              </header>
              <p className="border-t border-gray-200 pt-3 text-body whitespace-pre-wrap break-words text-ink">{post.content}</p>
            </article>
            <CommentSection postId={post.id} postHidden={post.hidden} onNotFound={refetch} />
          </>
        )}
      </div>
      <ConfirmDialog
        open={confirmOpen}
        title="이 글을 삭제할까요?"
        description="삭제한 글은 복구할 수 없어요. 글에 달린 댓글도 더 볼 수 없어요."
        confirmLabel="삭제"
        pending={deleting}
        onConfirm={handleDelete}
        onCancel={() => setConfirmOpen(false)}
      />
      {reportOpen && post && (
        <ReportSheet
          target={{ targetType: 'POST', targetId: post.id }}
          onClose={closeReport}
          onReported={() => {
            setReportOpen(false)
            showToast('신고했어요')
            // 이 신고로 숨겨졌을 수 있다(대기 신고 3건). 다시 받아 404면 찾을 수 없음 화면이 된다.
            refetch()
          }}
        />
      )}
    </>
  )
}
