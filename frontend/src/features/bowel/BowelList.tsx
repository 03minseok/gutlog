import { Link } from 'react-router'
import type { Bowel } from '../../api/bowel'
import { EmptyState } from '../../components/EmptyState'
import { StatusChip } from '../../components/StatusChip'
import { Icon } from '../../components/Icon'
import { useRecordFormLinkState } from '../../components/recordForm'
import { splitDateTime } from '../../lib/date'
import { GuardianWrittenBadge } from '../guardian/GuardianWrittenBadge'
import { useRecordApi } from '../guardian/RecordOwnerContext'
import { AddRecordLink, RecordSection } from '../record/RecordSection'
import { useDayRecords } from '../record/useDayRecords'
import { BleedingBadge } from './BleedingBadge'
import { bristolLabel, painLevelInfo } from './constants'

/**
 * 하루치 배변 목록. 혈변 기록은 옅은 blood 면 + 물방울 배지 + "혈변 있음" 문구로 눈에 띄게 표시한다.
 * canEdit이 false(보호자, '보기만')면 "＋ 추가"·빈 상태 링크 없이, 카드도 누를 수 없게 그린다.
 */
export function BowelList({ date, canEdit = true }: { date: string; canEdit?: boolean }) {
  const { bowel: bowelApi } = useRecordApi()
  const { state, reload } = useDayRecords(bowelApi.listByPeriod, date, '배변 기록을 불러오지 못했어요')
  const bleedingCount = state.status === 'ready' ? state.items.filter((b) => b.bleeding).length : 0

  return (
    <RecordSection
      title="배변"
      icon="waves"
      panel="bg-bowel-bg"
      iconColor="text-bowel"
      emptyMessage={<EmptyState message="이 날의 배변 기록이 없어요" to={canEdit ? `/record/bowel/new?date=${date}` : null} label="배변 기록하기" />}
      state={state}
      onRetry={reload}
      badge={bleedingCount > 0 && <BleedingBadge label={`혈변 ${bleedingCount}회`} />}
      action={canEdit && <AddRecordLink to={`/record/bowel/new?date=${date}`} label="배변" />}
      detailTo="/record/bowel"
      getKey={(bowel) => bowel.id}
      renderItem={(bowel) => <BowelCard bowel={bowel} readOnly={!canEdit} />}
    />
  )
}

/**
 * 배변 카드. 누르면 수정 화면.
 * readOnly(보호자, '보기만')면 ›와 hover 없이 내용만 보여주고, 메모는 줄이지 않고 전부 보여준다(따로 열어 볼 화면이 없어서).
 */
export function BowelCard({ bowel, readOnly = false }: { bowel: Bowel; readOnly?: boolean }) {
  const formLinkState = useRecordFormLinkState()
  const { time } = splitDateTime(bowel.bowelAt)
  const condition = bristolLabel(bowel.bowelCondition)
  const pain = painLevelInfo(bowel.painLevel)
  const summary = `${time} 배변: ${condition}, 통증 ${bowel.painLevel}${bowel.bleeding ? ', 혈변 있음' : ''}${bowel.writtenByGuardian ? ', 보호자 작성' : ''}`
  const className =
    'flex items-center gap-3 rounded-card border pt-2.5 pl-4 ' +
    (readOnly ? 'pr-4 ' : 'pr-2 ') +
    (bowel.memo ? 'pb-2.5 ' : 'pb-3.5 ') +
    (bowel.bleeding ? 'border-blood-border bg-blood-bg' : `border-gray-200 bg-white ${readOnly ? '' : 'hover:border-gray-300'}`)

  const body = (
    <>
      <span className="w-12 flex-none self-start text-body font-semibold tabular-nums">{time}</span>
      <div className="flex min-w-0 flex-1 flex-col gap-1.5 self-start">
        <span className="text-body">{condition}</span>
        <div className="flex flex-wrap items-center gap-1.5">
          {bowel.bleeding && <BleedingBadge label="혈변 있음" onTint />}
          <StatusChip onTint={bowel.bleeding}>
            통증 {bowel.painLevel} · {pain.label}
          </StatusChip>
          {bowel.writtenByGuardian && <GuardianWrittenBadge onTint={bowel.bleeding} />}
        </div>
        {bowel.memo && (
          <p className={`text-label text-gray-700 ${readOnly ? 'break-keep whitespace-pre-line' : 'truncate'}`}>{bowel.memo}</p>
        )}
      </div>
    </>
  )

  if (readOnly) return <div className={className}>{body}</div>
  return (
    <Link state={formLinkState} to={`/record/bowel/${bowel.id}/edit`} aria-label={`${summary}. 수정하기`} className={className}>
      {body}
      <Icon name="chevron_right" size={20} className="flex-none text-gray-400" />
    </Link>
  )
}
