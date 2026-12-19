import { useState } from 'react'
import { ErrorRow } from '../../components/ErrorRow'
import { formatDateWithDay, relativeDayLabel, todayParam } from '../../lib/date'
import { GuardianWrittenBadge } from '../guardian/GuardianWrittenBadge'
import { useRecordApi } from '../guardian/RecordOwnerContext'
import { DailyValueRow, DailyValueSection } from '../record/DailyValueSection'
import { useDayRecords } from '../record/useDayRecords'
import { SleepEntryForm } from './SleepEntryForm'
import { SLEEP_LOAD_ERROR, SLEEP_PATH, formatSleep } from './sleep'

/**
 * 기록 탭 수면 섹션. 보고 있는 날(= 일어난 날)의 수면 시간을 바로 등록·수정·삭제한다.
 * 아이콘·이름을 누르면 수면 상세(추이 그래프)로 간다.
 * canEdit이 false(보호자, '보기만')면 입력칸 없이 그날 값만 보여준다.
 */
export function SleepSection({ date, canEdit = true }: { date: string; canEdit?: boolean }) {
  const [today] = useState(todayParam)
  return (
    <DailyValueSection title="수면" icon="bedtime" detailTo={SLEEP_PATH}>
      {canEdit ? (
        <SleepEntryForm date={date} today={today} onChanged={() => {}} allowDelete />
      ) : (
        <SleepValue date={date} today={today} />
      )}
    </DailyValueSection>
  )
}

/** 보기만: "{오늘|어제|날짜} 일어나기까지" + 값. 실패하면 오류 문구 + 다시 시도. */
function SleepValue({ date, today }: { date: string; today: string }) {
  const { sleep: sleepApi } = useRecordApi()
  const { state, reload } = useDayRecords(sleepApi.listByPeriod, date, SLEEP_LOAD_ERROR)
  const dayText = relativeDayLabel(date, today) ?? formatDateWithDay(date)

  if (state.status === 'error') return <ErrorRow message={state.message} onRetry={reload} />
  const record = state.status === 'ready' ? (state.items[0] ?? null) : null
  return (
    <DailyValueRow
      label={`${dayText} 일어나기까지`}
      loading={state.status === 'loading'}
      value={record ? formatSleep(record.sleepMinutes) : null}
      badge={record?.writtenByGuardian && <GuardianWrittenBadge />}
    />
  )
}
