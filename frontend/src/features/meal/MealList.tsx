import { Link } from 'react-router'
import type { Meal } from '../../api/meal'
import { EmptyState } from '../../components/EmptyState'
import { Icon } from '../../components/Icon'
import { useRecordFormLinkState } from '../../components/recordForm'
import { splitDateTime } from '../../lib/date'
import { GuardianWrittenBadge } from '../guardian/GuardianWrittenBadge'
import { useRecordApi } from '../guardian/RecordOwnerContext'
import { AddRecordLink, RecordSection } from '../record/RecordSection'
import { useDayRecords } from '../record/useDayRecords'

/**
 * 하루치 식사 목록. 날짜가 바뀌면 다시 불러온다.
 * canEdit이 false(보호자, '보기만')면 "＋ 추가"·빈 상태 링크 없이, 카드도 누를 수 없게 그린다.
 */
export function MealList({ date, canEdit = true }: { date: string; canEdit?: boolean }) {
  const { meal: mealApi } = useRecordApi()
  const { state, reload } = useDayRecords(mealApi.listByPeriod, date, '식사 기록을 불러오지 못했어요')

  return (
    <RecordSection
      title="식사"
      icon="restaurant"
      panel="bg-meal-bg"
      iconColor="text-meal"
      emptyMessage={<EmptyState message="이 날의 식사 기록이 없어요" to={canEdit ? `/record/meal/new?date=${date}` : null} label="식사 기록하기" />}
      state={state}
      onRetry={reload}
      action={canEdit && <AddRecordLink to={`/record/meal/new?date=${date}`} label="식사" />}
      detailTo="/record/meal"
      getKey={(meal) => meal.id}
      renderItem={(meal) => <MealCard meal={meal} readOnly={!canEdit} />}
    />
  )
}

/**
 * 식사 카드: 시간 + 음식 이름(가운뎃점으로 이어 씀). 음식을 칩으로 그리면 각각 누를 수 있어 보여서 글자로 쓴다.
 * 누르면 수정 화면. readOnly(보호자, '보기만')면 ›와 hover 없이 내용만 보여준다.
 */
export function MealCard({ meal, readOnly = false }: { meal: Meal; readOnly?: boolean }) {
  const formLinkState = useRecordFormLinkState()
  const { time } = splitDateTime(meal.eatenAt)
  const body = (
    <>
      <span className="w-12 flex-none self-start text-body font-semibold tabular-nums">{time}</span>
      <div className="flex min-w-0 flex-1 flex-col gap-1.5 self-start">
        <p className="text-body break-keep text-ink">{meal.foods.join(' · ')}</p>
        {meal.writtenByGuardian && <GuardianWrittenBadge />}
      </div>
    </>
  )
  if (readOnly) {
    return <div className="flex items-center gap-3 rounded-card border border-gray-200 bg-white px-4 py-3.5">{body}</div>
  }
  return (
    <Link
      state={formLinkState}
      to={`/record/meal/${meal.id}/edit`}
      aria-label={`${time} 식사: ${meal.foods.join(', ')}${meal.writtenByGuardian ? ', 보호자 작성' : ''}. 수정하기`}
      className="flex items-center gap-3 rounded-card border border-gray-200 bg-white py-3.5 pr-2 pl-4 hover:border-gray-300"
    >
      {body}
      <Icon name="chevron_right" size={20} className="flex-none text-gray-400" />
    </Link>
  )
}
