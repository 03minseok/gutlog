import { useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { Navigate, useLocation, useNavigate, useParams } from 'react-router'
import { communityApi, type BoardType, type PostDetail } from '../../api/community'
import { isNotFound, messageOf } from '../../api/types'
import { Button } from '../../components/Button'
import { Field } from '../../components/Field'
import { FieldHint } from '../../components/FieldHint'
import { FormHeader } from '../../components/headers'
import { Icon } from '../../components/Icon'
import { InputBox, TextArea } from '../../components/InputBox'
import { NotFoundView } from '../../components/NotFoundView'
import { FormLoadStatus } from '../../components/RecordFormScreen'
import { useToast } from '../../components/toast/ToastContext'
import { BOARD_INFO, COMMUNITY_PATH, communityBoardPath, communityPostPath, isBoardType } from './constants'
import { blockedLabel, overLimitMessage, remainingOf, type PostFormValues } from './postForm'

/** 글쓰기·수정 화면으로 갈 때 넘기는 state. 닫거나 저장하면 history로 보던 화면에 돌아간다. */
export interface PostFormLinkState {
  /** 게시판 목록에서 글쓰기를 눌렀다 */
  fromList?: true
  /** 글 상세에서 수정을 눌렀다 */
  fromDetail?: true
}

/**
 * 글쓰기(/community/:board/new)·수정(/community/posts/:postId/edit) 공용 화면.
 * 흰 전체 화면 + 하단 탭(RecordFormLayout). 맨 위에 건강정보 공개 주의 안내(Q20, 동의 저장은 하지 않는다).
 * 제목 1~100자, 본문 1~5000자 (앞뒤 공백을 지운 뒤). 넘겨 써도 막지 않고 칸 아래 안내 + 저장 버튼 문구로 알린다.
 */
export function CommunityPostFormPage() {
  const { board, postId } = useParams()
  if (postId !== undefined) {
    const id = /^\d{1,18}$/.test(postId) ? Number(postId) : null
    return <EditPostForm key={postId} postId={id} />
  }
  if (!isBoardType(board)) return <Navigate to={COMMUNITY_PATH} replace />
  return <NewPostForm key={board} board={board} />
}

type BoardCheck = { status: 'loading' } | { status: 'ok' } | { status: 'notWritable' } | { status: 'error'; message: string }

/** 글쓰기. 들어올 때 게시판 목록으로 글쓰기 권한(canWrite)을 확인한다. 없으면(정보 게시판의 일반 사용자 등) 안내 화면. */
function NewPostForm({ board }: { board: BoardType }) {
  const navigate = useNavigate()
  const location = useLocation()
  const { showToast } = useToast()
  const fromList = (location.state as PostFormLinkState | null)?.fromList === true
  const [check, setCheck] = useState<BoardCheck>({ status: 'loading' })

  useEffect(() => {
    let cancelled = false
    communityApi
      .listBoards()
      .then((boards) => {
        if (cancelled) return
        setCheck(boards.some((b) => b.board === board && b.canWrite) ? { status: 'ok' } : { status: 'notWritable' })
      })
      .catch((err) => !cancelled && setCheck({ status: 'error', message: messageOf(err, '게시판을 확인하지 못했어요') }))
    return () => {
      cancelled = true
    }
  }, [board])

  const close = () => (fromList ? navigate(-1) : navigate(communityBoardPath(board), { replace: true }))
  const title = `${BOARD_INFO[board].label} 글쓰기`

  if (check.status !== 'ok') {
    return (
      <FormShell title={title} board={board} onClose={close}>
        {check.status === 'notWritable' ? (
          <NotFoundView title="글을 쓸 수 없는 게시판이에요" description="이 게시판은 읽기만 할 수 있어요." backLabel="글 목록으로" onBack={close} />
        ) : (
          <FormLoadStatus error={check.status === 'error' ? check.message : null} />
        )}
      </FormShell>
    )
  }

  return (
    <FormShell title={title} board={board} onClose={close}>
      <PostForm
        board={board}
        initial={{ title: '', content: '' }}
        submitLabel="올리기"
        onSubmit={async (values) => {
          const post = await communityApi.createPost({ board, ...values })
          showToast('글을 올렸어요')
          // 글쓰기 화면을 새 글 상세로 바꾼다. 상세에서 뒤로 가면 보던 목록이다.
          navigate(communityPostPath(post.id), { replace: true, state: fromList ? { fromList: true } : null })
        }}
      />
    </FormShell>
  )
}

type EditLoad = { status: 'loading' } | { status: 'ready'; post: PostDetail } | { status: 'notFound' } | { status: 'error'; message: string }

/** 글 수정. 내 글이 아니거나 숨겨진 글이면 상세로 돌려보낸다(숨겨진 내 글은 삭제만 할 수 있다, D8). */
function EditPostForm({ postId }: { postId: number | null }) {
  const navigate = useNavigate()
  const location = useLocation()
  const { showToast } = useToast()
  const fromDetail = (location.state as PostFormLinkState | null)?.fromDetail === true
  const [load, setLoad] = useState<EditLoad>(postId === null ? { status: 'notFound' } : { status: 'loading' })

  useEffect(() => {
    if (postId === null) return
    let cancelled = false
    communityApi
      .getPost(postId)
      .then((post) => !cancelled && setLoad({ status: 'ready', post }))
      .catch(
        (err) =>
          !cancelled &&
          setLoad(isNotFound(err) ? { status: 'notFound' } : { status: 'error', message: messageOf(err, '글을 불러오지 못했어요') }),
      )
    return () => {
      cancelled = true
    }
  }, [postId])

  const board = load.status === 'ready' ? load.post.board : null
  const close = () => {
    if (fromDetail) navigate(-1)
    else if (postId !== null && load.status !== 'notFound') navigate(communityPostPath(postId), { replace: true })
    else navigate(COMMUNITY_PATH, { replace: true })
  }

  if (load.status === 'ready' && (!load.post.mine || load.post.hidden)) {
    return <Navigate to={communityPostPath(load.post.id)} replace />
  }

  return (
    <FormShell title="글 수정" board={board} onClose={close}>
      {load.status === 'notFound' ? (
        <NotFoundView title="글을 찾을 수 없어요" description="삭제되었거나 숨겨진 글이에요." backLabel="게시판 목록으로" onBack={close} />
      ) : load.status !== 'ready' ? (
        <FormLoadStatus error={load.status === 'error' ? load.message : null} />
      ) : (
        <PostForm
          board={load.post.board}
          initial={{ title: load.post.title, content: load.post.content }}
          submitLabel="저장"
          requireChange
          onSubmit={async (values) => {
            await communityApi.updatePost(load.post.id, values)
            showToast('글을 고쳤어요')
            if (fromDetail) navigate(-1)
            else navigate(communityPostPath(load.post.id), { replace: true })
          }}
          onNotFound={() => setLoad({ status: 'notFound' })}
        />
      )}
    </FormShell>
  )
}

/** FormHeader(닫기 + 게시판 아이콘 + 제목) 아래에 본문. 화면 높이에 맞춰 본문만 안에서 스크롤한다. */
function FormShell({ title, board, onClose, children }: { title: string; board: BoardType | null; onClose: () => void; children: ReactNode }) {
  return (
    <div className="flex min-h-0 flex-1 flex-col bg-white">
      <FormHeader title={title} onClose={onClose} icon={board ? { name: BOARD_INFO[board].icon, color: 'text-gray-700' } : undefined} />
      {children}
    </div>
  )
}

interface PostFormProps {
  board: BoardType
  initial: PostFormValues
  submitLabel: string
  /** 수정: 바꾼 게 없으면 저장할 수 없다 */
  requireChange?: boolean
  /** 보내고 성공했을 때의 이동까지 맡는다. 실패하면 throw */
  onSubmit: (values: PostFormValues) => Promise<void>
  /** 보내다가 404 (그사이 지워졌거나 숨겨짐·읽을 수 없게 됨) */
  onNotFound?: () => void
}

function PostForm({ board, initial, submitLabel, requireChange = false, onSubmit, onNotFound }: PostFormProps) {
  const [values, setValues] = useState(initial)
  const [submitting, setSubmitting] = useState(false)
  const [submitError, setSubmitError] = useState<string | null>(null)

  const titleOver = overLimitMessage('title', values.title)
  const contentOver = overLimitMessage('content', values.content)
  const unchanged = requireChange && values.title.trim() === initial.title && values.content.trim() === initial.content
  const blocked = blockedLabel(values) ?? (unchanged ? '바꾼 내용이 없어요' : null)

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    if (blocked !== null || submitting) return
    setSubmitting(true)
    setSubmitError(null)
    try {
      await onSubmit({ title: values.title.trim(), content: values.content.trim() })
    } catch (err) {
      setSubmitting(false)
      if (isNotFound(err) && onNotFound) onNotFound()
      else setSubmitError(messageOf(err, '저장하지 못했어요. 다시 시도해 주세요.'))
    }
  }

  const update = (patch: Partial<PostFormValues>) => {
    setValues((v) => ({ ...v, ...patch }))
    setSubmitError(null)
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="flex min-h-0 flex-1 flex-col">
      <div className="flex flex-1 flex-col gap-6 overflow-y-auto px-4 pt-4 pb-6">
        <CautionNotice board={board} />

        <Field
          label="제목"
          kind="question"
          remaining={remainingOf('title', values.title)}
          hint={titleOver && <FieldHint tone="error">{titleOver}</FieldHint>}
        >
          <InputBox value={values.title} invalid={titleOver !== null} onChange={(e) => update({ title: e.target.value })} disabled={submitting} />
        </Field>

        <Field
          label="내용"
          kind="question"
          remaining={remainingOf('content', values.content)}
          hint={contentOver && <FieldHint tone="error">{contentOver}</FieldHint>}
        >
          <TextArea
            value={values.content}
            invalid={contentOver !== null}
            onChange={(e) => update({ content: e.target.value })}
            rows={12}
            disabled={submitting}
          />
        </Field>
      </div>

      <div className="flex flex-none flex-col gap-2 border-t border-gray-200 bg-white px-4 pt-2.5 pb-3">
        {submitError && <FieldHint tone="error">{submitError}</FieldHint>}
        <Button type="submit" disabled={blocked !== null || submitting}>
          {submitting ? '저장 중…' : (blocked ?? submitLabel)}
        </Button>
      </div>
    </form>
  )
}

/** 건강정보 공개 주의 (Q20). gray-100 rounded-control, `info` 16 + 13 gray-700, 첫 문장 600. */
function CautionNotice({ board }: { board: BoardType }) {
  return (
    <div className="flex items-start gap-1.5 rounded-control bg-gray-100 px-3 py-2.5 text-label text-gray-700">
      <Icon name="info" size={16} className="mt-0.5 flex-none" />
      <p>
        <span className="font-semibold">글은 {BOARD_INFO[board].label}을 볼 수 있는 회원 모두에게 공개돼요.</span> 질환·증상·복용하는 약 같은
        건강정보는 공개돼도 괜찮은 내용인지 한 번 더 확인해 주세요. 이름·연락처·다니는 병원처럼 나를 알아볼 수 있는 정보는 쓰지 마세요.
      </p>
    </div>
  )
}
