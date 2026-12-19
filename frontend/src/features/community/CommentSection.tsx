import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { communityApi, type CommunityComment } from '../../api/community'
import { isNotFound, messageOf } from '../../api/types'
import { Button } from '../../components/Button'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ErrorRow } from '../../components/ErrorRow'
import { FieldHint } from '../../components/FieldHint'
import { TextArea } from '../../components/InputBox'
import { SkeletonCards } from '../../components/Skeleton'
import { StatusChip } from '../../components/StatusChip'
import { useToast } from '../../components/toast/ToastContext'
import { AuthorLine } from './AuthorLine'
import { countVisible, isPlaceholder } from './comments'
import { COMMENT_MAX } from './constants'
import { formatListTime } from './format'
import { ReportSheet } from './ReportSheet'
import { useRefetchOnVisible } from './useRefetchOnVisible'

type ListState = { status: 'loading' } | { status: 'ready'; comments: CommunityComment[] } | { status: 'error'; message: string }

/** 지금 열려 있는 입력칸. 한 번에 하나만 연다. */
type Editor = { kind: 'reply'; parentId: number } | { kind: 'edit'; commentId: number } | null

interface CommentSectionProps {
  postId: number
  /** 숨겨진 내 글: 댓글·답글을 달거나 고칠 수 없다(400, D8). 삭제는 된다. */
  postHidden: boolean
  /** 댓글 동작이 404일 때. 글이 그사이 지워지거나 숨겨졌을 수 있어 글을 다시 받는다. */
  onNotFound: () => void
}

/**
 * 글 상세 아래 댓글 (design.md 4.2, 5.3, D4·D5).
 * - 최상위 댓글은 오래된 순, 답글은 각 댓글 아래 들여 쓴 줄에 오래된 순. "답글"은 최상위 댓글에만 있다.
 * - 자리만 남은 댓글은 "삭제된 댓글입니다" / "숨겨진 댓글입니다"만 보이고 누를 것이 없다.
 * - 내 댓글에 수정·삭제(확인창). 숨겨진 내 댓글은 삭제만.
 * - 쓰거나 고치거나 지우면 목록을 다시 받는다(자리 남김·사라짐을 서버가 계산한다). 앱으로 돌아와도 다시 받는다.
 */
export function CommentSection({ postId, postHidden, onNotFound }: CommentSectionProps) {
  const { showToast } = useToast()
  const [state, setState] = useState<ListState>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)
  const [editor, setEditor] = useState<Editor>(null)
  const [deleteId, setDeleteId] = useState<number | null>(null)
  const [reportId, setReportId] = useState<number | null>(null)
  const closeReport = useCallback(() => setReportId(null), [])
  const [deleting, setDeleting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  // 아래 새 댓글 입력칸: 등록에 성공하면 key를 바꿔 비운다. (다시 받기만 할 때는 쓰던 글을 지키려고 바꾸지 않는다)
  const [composerKey, setComposerKey] = useState(0)

  useEffect(() => {
    let cancelled = false
    communityApi
      .listComments(postId)
      .then((comments) => !cancelled && setState({ status: 'ready', comments }))
      .catch((err) => {
        if (cancelled) return
        if (isNotFound(err)) onNotFound()
        else setState({ status: 'error', message: messageOf(err, '댓글을 불러오지 못했어요') })
      })
    return () => {
      cancelled = true
    }
  }, [postId, reloadKey, onNotFound])

  const reload = useCallback(() => setReloadKey((k) => k + 1), [])
  useRefetchOnVisible(reload)

  /** 입력칸에서 보낸 요청이 실패했을 때: 404면 목록·글을 다시 받는다. 문구는 입력칸이 보여준다. */
  const handleFailure = (err: unknown) => {
    if (isNotFound(err)) {
      reload()
      onNotFound()
    }
    throw err
  }

  async function createComment(content: string, parentId?: number) {
    try {
      await communityApi.createComment(postId, { content, parentId })
    } catch (err) {
      handleFailure(err)
    }
    if (parentId === undefined) setComposerKey((k) => k + 1)
    setEditor(null)
    reload()
  }

  async function updateComment(commentId: number, content: string) {
    try {
      await communityApi.updateComment(commentId, content)
    } catch (err) {
      handleFailure(err)
    }
    setEditor(null)
    reload()
  }

  async function deleteComment() {
    if (deleteId === null) return
    setDeleting(true)
    setError(null)
    try {
      await communityApi.deleteComment(deleteId)
      showToast('댓글을 삭제했어요')
    } catch (err) {
      setError(messageOf(err, '삭제하지 못했어요. 다시 시도해 주세요.'))
      if (isNotFound(err)) onNotFound()
    }
    setDeleting(false)
    setDeleteId(null)
    reload()
  }

  const comments = state.status === 'ready' ? state.comments : []

  const renderComment = (comment: CommunityComment, isReply: boolean) => (
    <CommentItem
      key={comment.id}
      comment={comment}
      isReply={isReply}
      postHidden={postHidden}
      editing={editor?.kind === 'edit' && editor.commentId === comment.id}
      onReply={() => setEditor({ kind: 'reply', parentId: comment.id })}
      onEdit={() => setEditor({ kind: 'edit', commentId: comment.id })}
      onDelete={() => setDeleteId(comment.id)}
      onReport={() => setReportId(comment.id)}
      onCancelEdit={() => setEditor(null)}
      onSubmitEdit={(content) => updateComment(comment.id, content)}
    />
  )

  return (
    <section aria-labelledby="comments-title" className="flex flex-col rounded-card border border-gray-200 bg-white px-4 pt-3 pb-4">
      <h2 id="comments-title" className="py-1 text-section font-bold">
        댓글 <span className="text-gray-500 tabular-nums">{state.status === 'ready' ? countVisible(comments) : ''}</span>
      </h2>

      {state.status === 'loading' && <SkeletonCards count={2} height="h-14" />}
      {state.status === 'error' && <ErrorRow message={state.message} onRetry={reload} />}
      {error && <FieldHint tone="error">{error}</FieldHint>}

      {state.status === 'ready' &&
        (comments.length === 0 ? (
          <p className="py-3 text-body text-gray-500">아직 댓글이 없어요</p>
        ) : (
          <ul className="flex flex-col divide-y divide-gray-100">
            {comments.map((comment) => (
              <li key={comment.id} className="flex flex-col py-2">
                {renderComment(comment, false)}
                {(comment.replies.length > 0 || (editor?.kind === 'reply' && editor.parentId === comment.id)) && (
                  <ul aria-label="답글" className="mt-1 ml-1 flex flex-col gap-1 border-l-2 border-gray-100 pl-3">
                    {comment.replies.map((reply) => (
                      <li key={reply.id}>{renderComment(reply, true)}</li>
                    ))}
                    {editor?.kind === 'reply' && editor.parentId === comment.id && (
                      <li className="py-2">
                        <CommentComposer
                          label="답글"
                          submitLabel="등록"
                          autoFocus
                          onCancel={() => setEditor(null)}
                          onSubmit={(content) => createComment(content, comment.id)}
                        />
                      </li>
                    )}
                  </ul>
                )}
              </li>
            ))}
          </ul>
        ))}

      {state.status === 'ready' &&
        (postHidden ? (
          <p className="mt-2 rounded-control bg-gray-100 px-3 py-2.5 text-label text-gray-700">숨겨진 글에는 댓글을 달 수 없어요.</p>
        ) : (
          <div className="mt-2 border-t border-gray-200 pt-3">
            <CommentComposer key={composerKey} label="댓글" submitLabel="등록" onSubmit={(content) => createComment(content)} />
          </div>
        ))}

      <ConfirmDialog
        open={deleteId !== null}
        title="이 댓글을 삭제할까요?"
        description="삭제한 댓글은 복구할 수 없어요."
        confirmLabel="삭제"
        pending={deleting}
        onConfirm={deleteComment}
        onCancel={() => setDeleteId(null)}
      />
      {reportId !== null && (
        <ReportSheet
          target={{ targetType: 'COMMENT', targetId: reportId }}
          onClose={closeReport}
          onReported={() => {
            setReportId(null)
            showToast('신고했어요')
            // 이 신고로 숨겨졌을 수 있어 다시 받는다 (자리만 남거나 빠진다).
            reload()
          }}
        />
      )}
    </section>
  )
}

interface CommentItemProps {
  comment: CommunityComment
  isReply: boolean
  postHidden: boolean
  editing: boolean
  onReply: () => void
  onEdit: () => void
  onDelete: () => void
  onReport: () => void
  onCancelEdit: () => void
  onSubmitEdit: (content: string) => Promise<void>
}

/** 댓글 한 개: 작성자 줄 → (숨김 칩) 내용 → 동작(답글·수정·삭제 / 남의 댓글은 오른쪽에 신고). 자리만 남은 댓글은 문구만. */
function CommentItem({ comment, isReply, postHidden, editing, onReply, onEdit, onDelete, onReport, onCancelEdit, onSubmitEdit }: CommentItemProps) {
  if (isPlaceholder(comment)) {
    return <p className="py-2 text-body text-gray-500">{comment.deleted ? '삭제된 댓글입니다' : '숨겨진 댓글입니다'}</p>
  }
  const author = comment.author!
  // 답글은 최상위 댓글에만, 숨겨진 글·숨겨진 내 댓글에는 달 수 없다.
  const canReply = !isReply && !postHidden && !comment.hidden
  const canEdit = comment.mine && !comment.hidden && !postHidden

  return (
    <div className="flex flex-col gap-1 pt-1.5">
      <AuthorLine author={author} time={formatListTime(comment.createdAt)} edited={comment.edited} />
      {editing ? (
        <div className="py-1">
          <CommentComposer
            label="댓글 수정"
            initial={comment.content ?? ''}
            submitLabel="저장"
            requireChange
            autoFocus
            onCancel={onCancelEdit}
            onSubmit={onSubmitEdit}
          />
        </div>
      ) : (
        <>
          {comment.hidden && (
            <span className="flex items-center gap-1.5">
              <StatusChip icon="visibility_off">숨김</StatusChip>
              <span className="text-label text-gray-500">나에게만 보여요</span>
            </span>
          )}
          <p className="text-body whitespace-pre-wrap break-words text-ink">{comment.content}</p>
          <div className="-ml-2 flex items-center">
            {canReply && <ActionButton onClick={onReply}>답글</ActionButton>}
            {canEdit && <ActionButton onClick={onEdit}>수정</ActionButton>}
            {comment.mine && <ActionButton onClick={onDelete}>삭제</ActionButton>}
            {/* 신고는 남의 댓글에만 (내 댓글은 400). 줄 오른쪽 끝에 떼어 둔다. */}
            {!comment.mine && (
              <span className="-mr-2 ml-auto">
                <ActionButton onClick={onReport}>신고</ActionButton>
              </span>
            )}
          </div>
        </>
      )}
    </div>
  )
}

/** 댓글 아래 글자 버튼: 13/600 gray-500, 높이 44, hover ink */
function ActionButton({ onClick, children }: { onClick: () => void; children: string }) {
  return (
    <button type="button" onClick={onClick} className="h-11 rounded-control px-2 text-label font-semibold text-gray-500 hover:text-ink focus-ring">
      {children}
    </button>
  )
}

interface CommentComposerProps {
  /** 화면 낭독기 이름 */
  label: string
  initial?: string
  submitLabel: string
  /** 수정: 바꾼 게 없으면 보낼 수 없다 */
  requireChange?: boolean
  autoFocus?: boolean
  onCancel?: () => void
  /** 실패하면 throw — 문구를 입력칸 아래에 보인다 */
  onSubmit: (content: string) => Promise<void>
}

/** 댓글·답글·수정 입력칸: TextArea + 아래 줄(남은 글자 · 취소 · 등록). 1~1000자, 넘겨 써도 자르지 않고 안내한다. */
function CommentComposer({ label, initial = '', submitLabel, requireChange = false, autoFocus = false, onCancel, onSubmit }: CommentComposerProps) {
  const [value, setValue] = useState(initial)
  const [sending, setSending] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const length = value.trim().length
  const over = length > COMMENT_MAX
  const unchanged = requireChange && value.trim() === initial
  const disabled = length === 0 || over || unchanged || sending

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    if (disabled) return
    setSending(true)
    setError(null)
    try {
      await onSubmit(value.trim())
    } catch (err) {
      setError(messageOf(err, '등록하지 못했어요. 다시 시도해 주세요.'))
      setSending(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="flex flex-col gap-2">
      <TextArea
        aria-label={label}
        value={value}
        invalid={over}
        rows={onCancel ? 2 : 3}
        autoFocus={autoFocus}
        // 수정할 때 커서를 기존 글 끝에 둔다.
        onFocus={(e) => {
          const end = e.target.value.length
          e.target.setSelectionRange(end, end)
        }}
        disabled={sending}
        placeholder={onCancel ? undefined : '댓글을 남겨 보세요'}
        onChange={(e) => {
          setValue(e.target.value)
          setError(null)
        }}
      />
      {over && <FieldHint tone="error">{`댓글은 ${COMMENT_MAX}자 이하로 입력해 주세요 (${length - COMMENT_MAX}자 초과)`}</FieldHint>}
      {error && <FieldHint tone="error">{error}</FieldHint>}
      <div className="flex items-center gap-2">
        {!over && <span className="text-caption font-medium text-gray-500 tabular-nums">{COMMENT_MAX - length}자 남음</span>}
        <div className={`ml-auto grid gap-2 ${onCancel ? 'w-44 grid-cols-2' : 'w-22 grid-cols-1'}`}>
          {onCancel && (
            <Button variant="secondary" size="sm" onClick={onCancel} disabled={sending}>
              취소
            </Button>
          )}
          <Button type="submit" size="sm" disabled={disabled}>
            {sending ? '보내는 중' : submitLabel}
          </Button>
        </div>
      </div>
    </form>
  )
}
