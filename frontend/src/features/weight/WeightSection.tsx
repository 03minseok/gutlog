import { useState } from 'react'
import { ErrorRow } from '../../components/ErrorRow'
import { formatDateWithDay, relativeDayLabel, todayParam } from '../../lib/date'
import { GuardianWrittenBadge } from '../guardian/GuardianWrittenBadge'
import { useRecordApi } from '../guardian/RecordOwnerContext'
import { DailyValueRow, DailyValueSection } from '../record/DailyValueSection'
import { useDayRecords } from '../record/useDayRecords'
import { WEIGHT_LOAD_ERROR, WEIGHT_PATH } from './constants'
import { formatWeight } from './weight'
import { WeightEntryForm } from './WeightEntryForm'

/**
 * 기록 탭 체중 섹션 (수면 섹션과 같은 구성). 보고 있는 날의 체중을 바로 등록·수정·삭제한다.
 * 아이콘·이름을 누르면 체중 기록 화면(추이 그래프)으로 간다.
 * canEdit이 false(보호자, '보기만')면 입력칸 없이 그날 값만 보여준다.
 */
export function WeightSection({ date, canEdit = true }: { date: string; canEdit?: boolean }) {
  const [today] = useState(todayParam)
  return (
    <DailyValueSection title="체중" icon="monitor_weight" detailTo={WEIGHT_PATH}>
      {canEdit ? (
        <WeightEntryForm date={date} today={today} onSaved={() => {}} allowDelete />
      ) : (
        <WeightValue date={date} today={today} />
      )}
    </DailyValueSection>
  )
}

/** 보기만: "{오늘|어제|날짜} 체중" + 값. 실패하면 오류 문구 + 다시 시도. */
function WeightValue({ date, today }: { date: string; today: string }) {
  const { weight: weightApi } = useRecordApi()
  const { state, reload } = useDayRecords(weightApi.listByPeriod, date, WEIGHT_LOAD_ERROR)
  const dayText = relativeDayLabel(date, today) ?? formatDateWithDay(date)

  if (state.status === 'error') return <ErrorRow message={state.message} onRetry={reload} />
  const record = state.status === 'ready' ? (state.items[0] ?? null) : null
  return (
    <DailyValueRow
      label={`${dayText} 체중`}
      loading={state.status === 'loading'}
      value={record ? `${formatWeight(record.weight)}kg` : null}
      badge={record?.writtenByGuardian && <GuardianWrittenBadge />}
    />
  )
}
