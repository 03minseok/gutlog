import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { MonthCalendar } from '../../components/MonthCalendar'
import { TabHeader } from '../../components/headers'
import { isValidDateParam, todayParam } from '../../lib/date'
import { BowelList } from '../bowel/BowelList'
import { NothingSharedCard } from '../guardian/NothingSharedCard'
import { useRecordOwner, useRecordPermission } from '../guardian/RecordOwnerContext'
import { MealList } from '../meal/MealList'
import { MedicationSection } from '../medication/MedicationSection'
import { SleepSection } from '../sleep/SleepSection'
import { WeightSection } from '../weight/WeightSection'

/**
 * 기록 탭. 날짜를 골라 그날의 기록을 본다.
 * 보던 날짜는 URL(?date=)에 둬서 수정 화면에 다녀와도 유지된다.
 * 맨 위 한 달 달력에서 날짜를 누르면 그날 기록으로 이동한다.
 * 순서는 식사 · 배변 · 복약 · 수면 · 체중. 복약은 따로 입력 화면 없이 섹션에서 바로 체크하고,
 * 수면(일어난 날)·체중은 그날 한 줄이라 섹션 안에서 바로 등록·수정·삭제한다.
 * 보호자는 환자가 공개한 종류만 보고, '보기만'인 종류는 추가·수정·삭제·체크 없이 본다. 5종 모두 비공개면 안내 카드만.
 */
export function RecordPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const [today] = useState(todayParam)
  const param = searchParams.get('date')
  const date = isValidDateParam(param) && param <= today ? param : today
  const changeDate = (next: string) => setSearchParams({ date: next }, { replace: true })
  const { currentPatient } = useRecordOwner()
  const can = useRecordPermission()
  const [meal, bowel, medication, sleep, weight] = (['meal', 'bowel', 'medication', 'sleep', 'weight'] as const).map(can)
  const nothingVisible = ![meal, bowel, medication, sleep, weight].some((p) => p.canView)

  return (
    <div className="flex flex-1 flex-col">
      <TabHeader title="기록" />
      <div className="flex flex-col gap-4 px-4 pt-1 pb-6">
        {currentPatient && nothingVisible ? (
          <NothingSharedCard nickname={currentPatient.nickname} />
        ) : (
          <>
            <MonthCalendar date={date} max={today} onChange={changeDate} />
            {meal.canView && <MealList date={date} canEdit={meal.canEdit} />}
            {bowel.canView && <BowelList date={date} canEdit={bowel.canEdit} />}
            {medication.canView && <MedicationSection date={date} canEdit={medication.canEdit} />}
            {sleep.canView && <SleepSection date={date} canEdit={sleep.canEdit} />}
            {weight.canView && <WeightSection date={date} canEdit={weight.canEdit} />}
          </>
        )}
      </div>
    </div>
  )
}
