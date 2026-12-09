import { useCallback, useState } from 'react'
import { useSearchParams } from 'react-router'
import { useAuth } from '../../auth/AuthContext'
import { Icon } from '../../components/Icon'
import { toDateParam } from '../../lib/date'
import { ACCESS_RECORD_TYPES } from '../guardian/access'
import { useRecordOwner, useRecordPermission } from '../guardian/RecordOwnerContext'
import { WeightCard } from '../weight/WeightCard'
import { ProfileSheet } from './ProfileSheet'
import { TodaySummaryCard } from './TodaySummaryCard'

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

function greeting(hour: number) {
  if (hour < 11) return '좋은 아침이에요'
  if (hour < 17) return '오늘 하루 어떠세요'
  return '오늘도 수고하셨어요'
}

/**
 * 홈. 왼쪽 위 프로필 네모, 오늘 날짜, 인사말, 오늘의 기록 카드, 체중 카드.
 * - 프로필 네모: 보호자는 보고 있는 환자의 첫 글자 → 환자 선택 시트. 그 외는 내 첫 글자 → 내 정보 시트.
 * - 보호자는 인사말 아래에 누구의 기록을 보고 있는지 보여주고, 환자가 공개한 종류만 그린다.
 */
export function HomePage() {
  const { user } = useAuth()
  const { currentPatient } = useRecordOwner()
  const can = useRecordPermission()
  // 화면에 들어온 시각 기준으로 고정한다. (렌더마다 바뀌지 않게)
  const [now] = useState(() => new Date())
  // 시트가 열린 것은 주소(?sheet=profile)에 둔다. 시트를 열며 환자 목록을 다시 받다가 보던 환자가 해제돼
  // 화면 전체가 다른 환자로 다시 그려져도(RecordOwnerProvider의 key) 시트가 닫히지 않게 하려는 것이다.
  const [searchParams, setSearchParams] = useSearchParams()
  const sheetOpen = searchParams.get('sheet') === 'profile'
  const openSheet = () => setSearchParams({ sheet: 'profile' }, { replace: true })
  const closeSheet = useCallback(() => setSearchParams({}, { replace: true }), [setSearchParams])
  const dateLabel = `${now.getMonth() + 1}월 ${now.getDate()}일 ${WEEKDAYS[now.getDay()]}요일`

  const isGuardian = user?.role === 'GUARDIAN'
  const profileName = currentPatient?.nickname ?? user?.nickname ?? ''
  const showSummary = (['meal', 'bowel', 'medication', 'sleep'] as const).some((type) => can(type).canView)
  const weight = can('weight')
  const nothingVisible = ACCESS_RECORD_TYPES.every(({ type }) => !can(type).canView)

  return (
    <div className="flex flex-col gap-5 px-4 pt-3 pb-6">
      <button
        type="button"
        onClick={openSheet}
        aria-haspopup="dialog"
        aria-label={isGuardian ? `환자 선택, 지금 ${profileName}님` : '내 정보'}
        className="flex h-11 w-11 items-center justify-center rounded-tile bg-sky-100 text-section font-bold text-sky-800"
      >
        {profileName.slice(0, 1)}
      </button>

      <div className="flex flex-col gap-1">
        <p className="text-label font-semibold text-sky-700">{dateLabel}</p>
        <h1 className="text-title font-bold tracking-[-0.015em]">
          {greeting(now.getHours())}
          {user && (
            <>
              <br />
              {user.nickname}님
            </>
          )}
        </h1>
        {currentPatient && (
          <p className="mt-1 text-body text-gray-700">
            <b className="font-semibold">{currentPatient.nickname}</b>님의 기록을 보고 있어요
          </p>
        )}
      </div>

      {showSummary && <TodaySummaryCard today={toDateParam(now)} />}
      {weight.canView && <WeightCard canEdit={weight.canEdit} />}
      {currentPatient && nothingVisible && (
        <section className="flex flex-col items-center gap-2 rounded-card border border-gray-200 bg-white px-4 py-8 text-center">
          <Icon name="lock" size={28} className="text-gray-400" />
          <p className="text-body font-semibold">{currentPatient.nickname}님이 공개한 기록이 없어요</p>
          <p className="text-label text-gray-500">환자가 공개 범위를 바꾸면 여기에 보여요.</p>
        </section>
      )}

      {sheetOpen && <ProfileSheet onClose={closeSheet} />}
    </div>
  )
}
