import { useId, useState } from 'react'
import { Link } from 'react-router'
import { FieldHint } from '../../components/FieldHint'
import { Icon } from '../../components/Icon'
import { formatDateWithDay, relativeDayLabel, todayParam } from '../../lib/date'
import { GuardianWrittenBadge } from '../guardian/GuardianWrittenBadge'
import { useRecordApi } from '../guardian/RecordOwnerContext'
import { useDayRecords } from '../record/useDayRecords'
import { SleepEntryForm } from './SleepEntryForm'
import { SLEEP_LOAD_ERROR, SLEEP_PATH, formatSleep } from './sleep'

/**
 * 기록 탭 맨 아래 수면 섹션. 보고 있는 날(= 일어난 날)의 수면 시간을 바로 등록·수정·삭제한다.
 * 수면은 식사·배변·복약처럼 카테고리 색이 없어 흰 카드(1px gray-200)로 묶고, 아이콘 박스는 gray-100 면에 gray-700 아이콘.
 * 아이콘·이름을 누르면 수면 상세(추이 그래프)로 간다.
 * canEdit이 false(보호자, '보기만')면 입력칸 없이 그날 값만 보여준다.
 */
export function SleepSection({ date, canEdit = true }: { date: string; canEdit?: boolean }) {
  const titleId = useId()
  const [today] = useState(todayParam)

  return (
    <section className="flex flex-col gap-3 rounded-card border border-gray-200 bg-white px-3 pt-2 pb-3" aria-labelledby={titleId}>
      <div className="flex items-center gap-2 px-1">
        <Link to={SLEEP_PATH} aria-label="수면 자세히 보기" className="-my-2 -ml-1 flex h-11 items-center gap-2 rounded-control pr-0.5 pl-1">
          <span className="flex h-7 w-7 items-center justify-center rounded-inner bg-gray-100 text-gray-700">
            <Icon name="bedtime" size={16} />
          </span>
          <h2 id={titleId} className="text-section font-bold">
            수면
          </h2>
          <Icon name="chevron_right" size={18} className="-ml-1 text-gray-400" />
        </Link>
      </div>
      <div className="px-1">
        {canEdit ? (
          <SleepEntryForm date={date} today={today} onChanged={() => {}} allowDelete />
        ) : (
          <SleepValue date={date} today={today} />
        )}
      </div>
    </section>
  )
}

/**
 * 보기만일 때: gray-100 rounded-control 한 줄(min-h-11) — "{오늘|어제|날짜} 일어나기까지" 15 gray-700 + 오른쪽 값 15/700.
 * 없으면 "기록 없음", 실패하면 오류 문구 + 다시 시도.
 */
function SleepValue({ date, today }: { date: string; today: string }) {
  const { sleep: sleepApi } = useRecordApi()
  const { state, reload } = useDayRecords(sleepApi.listByPeriod, date, SLEEP_LOAD_ERROR)
  const dayText = relativeDayLabel(date, today) ?? formatDateWithDay(date)

  if (state.status === 'error') {
    return (
      <div className="flex min-h-11 items-center justify-between gap-2 rounded-control bg-error-bg py-1 pr-1 pl-3">
        <FieldHint tone="error">{state.message}</FieldHint>
        <button type="button" onClick={reload} className="flex h-11 flex-none items-center gap-1 rounded-control px-3 text-label font-semibold text-ink">
          <Icon name="refresh" size={18} />
          다시 시도
        </button>
      </div>
    )
  }
  const record = state.status === 'ready' ? (state.items[0] ?? null) : null
  return (
    <div className="flex min-h-11 items-center justify-between gap-2 rounded-control bg-gray-100 px-3">
      <span className="text-body text-gray-700">{dayText} 일어나기까지</span>
      {state.status === 'loading' ? (
        <span role="status" aria-label="불러오는 중" className="h-4 w-16 animate-pulse rounded-control bg-gray-200" />
      ) : record ? (
        <span className="flex items-center gap-2">
          {record.writtenByGuardian && <GuardianWrittenBadge />}
          <span className="text-body font-bold text-ink tabular-nums">{formatSleep(record.sleepMinutes)}</span>
        </span>
      ) : (
        <span className="text-label font-semibold text-gray-500">기록 없음</span>
      )}
    </div>
  )
}
