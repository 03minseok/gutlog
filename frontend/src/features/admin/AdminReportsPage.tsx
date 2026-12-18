import { useCallback, useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { adminCommunityApi, type AdminReportTarget, type AdminReportView } from '../../api/community'
import { isNotFound, messageOf } from '../../api/types'
import { Button } from '../../components/Button'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { EmptyState } from '../../components/EmptyState'
import { ErrorRow } from '../../components/ErrorRow'
import { FieldHint } from '../../components/FieldHint'
import { FormHeader } from '../../components/headers'
import { SegmentedControl } from '../../components/SegmentedControl'
import { SkeletonCards } from '../../components/Skeleton'
import { StatusChip } from '../../components/StatusChip'
import { useToast } from '../../components/toast/ToastContext'
import { RoleBadge } from '../community/AuthorLine'
import { BOARD_INFO, REPORT_REASONS } from '../community/constants'
import { formatListTime } from '../community/format'
import { useRefetchOnVisible } from '../community/useRefetchOnVisible'

type ListState = { status: 'loading' } | { status: 'ready'; items: AdminReportTarget[] } | { status: 'error'; message: string }
type Action = 'hide' | 'dismiss' | 'restore'

const VIEW_OPTIONS = [
  { value: 'PENDING', label: '처리 대기' },
  { value: 'HIDDEN', label: '숨김' },
] as const

/** 내용이 이보다 길거나 줄이 많으면 접어 두고 "전체 보기"를 둔다. */
const LONG_CONTENT = { chars: 200, lines: 6 }

/** 주소의 view 값 (없거나 잘못되면 처리 대기) */
function parseView(value: string | null): AdminReportView {
  return value === 'HIDDEN' ? 'HIDDEN' : 'PENDING'
}

/**
 * 관리자 신고 관리 (/admin/reports?view=PENDING|HIDDEN). 신고는 대상(글·댓글)별로 묶여 온다 (design.md 5.5).
 * - 처리 대기: 대기 신고가 있는 대상(자동 숨김된 것 포함). 숨김 확정 / 기각.
 * - 숨김: 지금 숨겨진 대상(자동 숨김·숨김 확정). 되살리기.
 * 관리자는 숨기거나 지운 대상의 내용도 여기서 본다(일반 화면에서는 관리자도 숨겨진 남의 글을 볼 수 없다).
 */
export function AdminReportsPage() {
  const navigate = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const view = parseView(searchParams.get('view'))

  return (
    <div className="flex min-h-0 flex-1 flex-col bg-white">
      <FormHeader title="신고 관리 (관리자)" icon={{ name: 'flag', color: 'text-gray-700' }} onClose={() => navigate('/mypage')} />
      <div className="flex-none border-b border-gray-100 px-4 py-3">
        <SegmentedControl
          label="목록"
          options={VIEW_OPTIONS}
          value={view}
          onChange={(next) => setSearchParams(next === 'PENDING' ? {} : { view: next }, { replace: true })}
        />
      </div>
      {/* 목록을 바꾸면 상태를 새로 시작한다. */}
      <ReportList key={view} view={view} />
    </div>
  )
}

function ReportList({ view }: { view: AdminReportView }) {
  const { showToast } = useToast()
  const [state, setState] = useState<ListState>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)
  const [confirm, setConfirm] = useState<{ action: Action; target: AdminReportTarget } | null>(null)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<string | null>(null)

  // 다시 받을 때는 보던 목록을 그대로 두고 바꿔 끼운다(처리 뒤 깜빡이지 않게).
  useEffect(() => {
    let cancelled = false
    adminCommunityApi
      .listReports(view)
      .then((items) => !cancelled && setState({ status: 'ready', items }))
      .catch((err) => !cancelled && setState({ status: 'error', message: messageOf(err, '신고 목록을 불러오지 못했어요') }))
    return () => {
      cancelled = true
    }
  }, [view, reloadKey])

  const reload = useCallback(() => setReloadKey((k) => k + 1), [])
  useRefetchOnVisible(reload)

  async function run() {
    if (!confirm || pending) return
    const { action, target } = confirm
    setPending(true)
    setError(null)
    try {
      await adminCommunityApi[action](target.targetType, target.targetId)
      showToast(DONE_TOAST[action])
    } catch (err) {
      // 404: 다른 관리자가 먼저 처리했거나 상태가 바뀌었다. 문구를 보이고 목록을 다시 받는다.
      setError(isNotFound(err) ? '이미 처리됐거나 상태가 바뀐 신고예요. 목록을 다시 불러왔어요.' : messageOf(err, '처리하지 못했어요. 다시 시도해 주세요.'))
    } finally {
      setPending(false)
      setConfirm(null)
      reload()
    }
  }

  const dialog = confirm ? confirmText(confirm.action, confirm.target) : null

  return (
    <div className="flex-1 overflow-y-auto bg-gray-50 px-4 pt-3 pb-6">
      {error && (
        <div className="pb-3">
          <FieldHint tone="error">{error}</FieldHint>
        </div>
      )}
      {state.status === 'loading' && <SkeletonCards count={3} height="h-40" />}
      {state.status === 'error' && <ErrorRow message={state.message} onRetry={reload} />}
      {state.status === 'ready' &&
        (state.items.length === 0 ? (
          <EmptyState message={view === 'PENDING' ? '처리할 신고가 없어요' : '숨겨진 글·댓글이 없어요'} />
        ) : (
          <>
            <p className="px-1 pb-2 text-label text-gray-500 tabular-nums">{state.items.length}건 · 최근 신고 순</p>
            <ul className="flex flex-col gap-3">
              {state.items.map((target) => (
                <ReportCard
                  key={`${target.targetType}-${target.targetId}`}
                  target={target}
                  view={view}
                  disabled={pending}
                  onAction={(action) => {
                    setError(null)
                    setConfirm({ action, target })
                  }}
                />
              ))}
            </ul>
          </>
        ))}

      <ConfirmDialog
        open={dialog !== null}
        title={dialog?.title ?? ''}
        description={dialog?.description}
        confirmLabel={dialog?.label ?? ''}
        confirmIcon={null}
        confirmVariant="primary"
        pending={pending}
        onConfirm={run}
        onCancel={() => !pending && setConfirm(null)}
      />
    </div>
  )
}

const DONE_TOAST: Record<Action, string> = {
  hide: '숨김을 확정했어요',
  dismiss: '신고를 기각했어요',
  restore: '다시 보이게 했어요',
}

/** 확인창 문구. 기각·되살리기는 되돌릴 수 없고, 새 신고가 3건 쌓여야 다시 숨겨진다 (D10). */
function confirmText(action: Action, target: AdminReportTarget) {
  const what = target.targetType === 'POST' ? '글' : '댓글'
  const deletedNote = target.deleted ? ` 작성자가 삭제한 ${what}이라 다시 보이지는 않아요.` : ''
  switch (action) {
    case 'hide':
      return {
        title: '숨김을 확정할까요?',
        description: `이 ${what}은 작성자에게만 보여요. 숨김 목록에서 다시 보이게 할 수 있어요.`,
        label: '숨김 확정',
      }
    case 'dismiss':
      return {
        title: '신고를 기각할까요?',
        description:
          (target.hidden ? `숨김이 풀려 이 ${what}이 다시 보여요. ` : '') +
          `대기 신고 ${target.pendingCount}건이 기각되고 되돌릴 수 없어요. 새 신고가 3건 쌓여야 다시 숨겨져요.` +
          deletedNote,
        label: '기각',
      }
    case 'restore':
      return {
        title: '다시 보이게 할까요?',
        description: `숨김이 풀리고 이 ${what}의 신고는 모두 기각돼요. 새 신고가 3건 쌓여야 다시 숨겨져요.` + deletedNote,
        label: '되살리기',
      }
  }
}

/**
 * 신고 상자 제목. reasonCounts는 기각되지 않은 신고(대기 + 숨김 확정)로 센다.
 * 숨겨졌는데 대기 신고가 있으면 3건으로 자동 숨김된 뒤 아직 처리하지 않은 것이다.
 */
function reportSummary(target: AdminReportTarget): string {
  const total = Object.values(target.reasonCounts).reduce((sum, n) => sum + n, 0)
  if (target.pendingCount === 0) return `숨김 확정 · 신고 ${total}건`
  return `${target.hidden ? '자동 숨김 · ' : ''}처리 대기 신고 ${target.pendingCount}건`
}

interface ReportCardProps {
  target: AdminReportTarget
  view: AdminReportView
  disabled: boolean
  onAction: (action: Action) => void
}

/** 신고된 대상 하나: 종류·게시판·상태 → 내용(길면 접힘)·작성자 → 신고 사유별 건수·기타 사유 → 처리 버튼 */
function ReportCard({ target, view, disabled, onAction }: ReportCardProps) {
  const [expanded, setExpanded] = useState(false)
  const long = target.content.length > LONG_CONTENT.chars || target.content.split('\n').length > LONG_CONTENT.lines
  const reasons = REPORT_REASONS.filter((r) => target.reasonCounts[r.value] > 0)

  return (
    <li className="flex flex-col gap-3 rounded-card border border-gray-200 bg-white p-4">
      <div className="flex flex-wrap items-center gap-1.5">
        <StatusChip>{target.targetType === 'POST' ? '글' : '댓글'}</StatusChip>
        <span className="text-label text-gray-500">{BOARD_INFO[target.board].label}</span>
        {target.hidden && <StatusChip icon="visibility_off">숨김</StatusChip>}
        {target.deleted && <StatusChip icon="delete">작성자가 삭제</StatusChip>}
        <span className="ml-auto text-label text-gray-500 tabular-nums">{formatListTime(target.lastReportedAt)}</span>
      </div>

      <div className="flex flex-col gap-1.5">
        {target.title && <p className="text-body font-bold break-words">{target.title}</p>}
        <p className={`text-body break-words whitespace-pre-wrap ${long && !expanded ? 'line-clamp-6' : ''}`}>{target.content}</p>
        {long && (
          <button
            type="button"
            onClick={() => setExpanded((v) => !v)}
            aria-expanded={expanded}
            className="-ml-2 flex h-11 w-fit items-center rounded-control px-2 text-label font-semibold text-gray-500 hover:text-ink focus-ring"
          >
            {expanded ? '접기' : '전체 보기'}
          </button>
        )}
        <span className="flex min-w-0 items-center gap-1.5 text-label text-gray-500">
          작성자
          <span className="min-w-0 truncate font-semibold text-gray-700">{target.author.nickname}</span>
          <RoleBadge author={target.author} />
        </span>
      </div>

      <div className="flex flex-col gap-2 rounded-control bg-gray-100 p-3">
        <p className="text-label font-semibold text-gray-700 tabular-nums">
          {reportSummary(target)}
        </p>
        <ul className="flex flex-wrap gap-1.5">
          {reasons.map((r) => (
            <li key={r.value}>
              <StatusChip onTint>
                {r.title} {target.reasonCounts[r.value]}
              </StatusChip>
            </li>
          ))}
        </ul>
        {target.otherDetails.length > 0 && (
          <ul className="flex flex-col gap-1">
            {target.otherDetails.map((detail, i) => (
              <li key={i} className="text-label break-words whitespace-pre-wrap text-gray-700">
                “{detail}”
              </li>
            ))}
          </ul>
        )}
      </div>

      {view === 'PENDING' ? (
        <div className="grid grid-cols-2 gap-2">
          <Button variant="secondary" size="sm" disabled={disabled} onClick={() => onAction('dismiss')}>
            기각
          </Button>
          <Button size="sm" disabled={disabled} onClick={() => onAction('hide')}>
            숨김 확정
          </Button>
        </div>
      ) : (
        <Button variant="secondary" size="sm" disabled={disabled} onClick={() => onAction('restore')}>
          되살리기
        </Button>
      )}
    </li>
  )
}
