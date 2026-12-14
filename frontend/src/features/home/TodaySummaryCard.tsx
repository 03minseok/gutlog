import { useEffect, useState, type ReactNode } from 'react'
import { Link } from 'react-router'
import { Icon } from '../../components/Icon'
import { TextLink } from '../../components/TextLink'
import { useRecordFormLinkState } from '../../components/recordForm'
import { splitDateTime } from '../../lib/date'
import { useRecordApi, useRecordPermission } from '../guardian/RecordOwnerContext'
import { SLEEP_PATH, formatSleep } from '../sleep/sleep'
import { WEIGHT_PATH } from '../weight/constants'
import { formatWeight } from '../weight/weight'

/** 요청 하나의 상태. 로딩·실패·결과를 화면에서 구분해 보여준다. */
type Load<T> = { status: 'loading' } | { status: 'error' } | { status: 'ready'; value: T }

const LOADING = { status: 'loading' } as const

/** 보이는 칸 수(1~3)에 맞는 열 수. Tailwind가 찾을 수 있게 클래스 이름을 그대로 적는다. */
const GRID_COLS: Record<number, string> = { 1: 'grid-cols-1', 2: 'grid-cols-2', 3: 'grid-cols-3' }
const FAILED = { status: 'error' } as const

interface BowelSummary {
  count: number
  bleeding: number
  /** 오늘 마지막 혈변 기록 시각 'HH:mm' */
  lastBleedingTime: string | null
}

/**
 * 오늘의 기록 카드. 요약 API가 아직 없어서
 * 식사·배변은 오늘 하루 기간 조회 결과의 개수, 복약은 날짜별 조회의 n / m(DAILY 약의 회차만)으로 채운다.
 * - 불러오는 중: 회색 막대, 실패: "불러오지 못함", 매일 먹는 약 없음(m = 0): "약 없음" — 숫자와 같은 높이 한 줄로 써서 칸 높이를 맞춘다.
 * - 식사·배변·복약은 각자 카테고리 배경색 칸으로 나눠 구분한다. (순서는 식사 · 배변 · 복약)
 *   칸 윗줄("식사 ›")을 누르면 그 기록의 상세 화면, 숫자 옆 ＋를 누르면 바로 기록한다.
 *   ＋: 식사·배변 → 입력 화면, 복약 → 기록 탭(복약은 따로 입력 화면 없이 섹션에서 체크한다).
 * - 오른쪽 위 "전체 보기 ›"는 기록 탭(오늘)으로 이동한다.
 * - 오늘 혈변 기록이 있으면 카드 아래에 혈변 줄(물방울 아이콘 + 횟수 + 마지막 시각)을 보여준다.
 * - 아래 수면 한 줄: 오늘 일어나기까지 잔 시간(오늘 날짜 기록). 누르면 수면 상세 화면.
 * - 맨 아래 체중 한 줄: 오늘 체중. 누르면 체중 기록 화면. (줄 순서는 혈변 → 수면 → 체중)
 * - 보호자는 공개된 종류만 보여주고 비공개 종류는 요청하지 않는다. 칸이 줄면 남은 칸이 폭을 나눈다.
 *   ＋는 '수정 가능'일 때만 둔다. (보여줄 종류가 하나도 없으면 홈이 이 카드를 그리지 않는다)
 */
export function TodaySummaryCard({ today }: { today: string }) {
  const [meal, setMeal] = useState<Load<number>>(LOADING)
  const [medication, setMedication] = useState<Load<{ taken: number; total: number }>>(LOADING)
  const [bowel, setBowel] = useState<Load<BowelSummary>>(LOADING)
  /** 오늘 수면 시간(분). 기록이 없으면 null */
  const [sleep, setSleep] = useState<Load<number | null>>(LOADING)
  /** 오늘 체중(kg). 기록이 없으면 null */
  const [weight, setWeight] = useState<Load<number | null>>(LOADING)
  const { meal: mealApi, bowel: bowelApi, medication: medicationApi, sleep: sleepApi, weight: weightApi } = useRecordApi()
  const can = useRecordPermission()
  const mealPerm = can('meal')
  const bowelPerm = can('bowel')
  const medicationPerm = can('medication')
  const sleepPerm = can('sleep')
  const weightPerm = can('weight')

  useEffect(() => {
    let cancelled = false
    // 401은 인터셉터가 처리한다. 보이지 않는 종류는 요청하지 않는다(보호자에게는 404).
    if (mealPerm.canView)
      mealApi
        .listByPeriod(today, today)
        .then((meals) => !cancelled && setMeal({ status: 'ready', value: meals.length }))
        .catch(() => !cancelled && setMeal(FAILED))
    if (medicationPerm.canView)
      medicationApi
        .daily(today)
        .then(
          (daily) =>
            !cancelled && setMedication({ status: 'ready', value: { taken: daily.dailyTakenCount, total: daily.dailyTotalCount } }),
        )
        .catch(() => !cancelled && setMedication(FAILED))
    if (bowelPerm.canView)
      bowelApi
        .listByPeriod(today, today)
        .then((bowels) => {
          if (cancelled) return
          const bleeding = bowels.filter((b) => b.bleeding)
          // 기간 조회 결과는 시각 순으로 정렬되어 온다.
          const last = bleeding.at(-1)
          setBowel({
            status: 'ready',
            value: { count: bowels.length, bleeding: bleeding.length, lastBleedingTime: last ? splitDateTime(last.bowelAt).time : null },
          })
        })
        .catch(() => !cancelled && setBowel(FAILED))
    if (sleepPerm.canView)
      sleepApi
        .listByPeriod(today, today)
        .then((records) => !cancelled && setSleep({ status: 'ready', value: records[0]?.sleepMinutes ?? null }))
        .catch(() => !cancelled && setSleep(FAILED))
    if (weightPerm.canView)
      weightApi
        .listByPeriod(today, today)
        .then((records) => !cancelled && setWeight({ status: 'ready', value: records[0]?.weight ?? null }))
        .catch(() => !cancelled && setWeight(FAILED))
    return () => {
      cancelled = true
    }
  }, [
    today,
    mealApi,
    bowelApi,
    medicationApi,
    sleepApi,
    weightApi,
    mealPerm.canView,
    bowelPerm.canView,
    medicationPerm.canView,
    sleepPerm.canView,
    weightPerm.canView,
  ])

  const columnCount = [mealPerm, bowelPerm, medicationPerm].filter((p) => p.canView).length

  return (
    <section className="flex flex-col gap-3.5 rounded-card border border-gray-200 bg-white px-4 pt-3 pb-4" aria-labelledby="today-summary">
      <div className="flex items-center justify-between">
        <h2 id="today-summary" className="text-section font-bold">
          오늘의 기록
        </h2>
        <TextLink kind="go" to="/record" className="-my-2.5">
          전체 보기
        </TextLink>
      </div>
      {columnCount > 0 && (
        <div className={`grid gap-2 ${GRID_COLS[columnCount]}`}>
          {mealPerm.canView && (
            <Column detailTo="/record/meal" addTo={mealPerm.canEdit ? '/record/meal/new' : null} icon="restaurant" label="식사" addLabel="식사 기록하기" color="text-meal" className="bg-meal-bg">
              <Value load={meal} render={(count) => <Count value={count} unit="회" />} />
            </Column>
          )}
          {bowelPerm.canView && (
            <Column detailTo="/record/bowel" addTo={bowelPerm.canEdit ? '/record/bowel/new' : null} icon="waves" label="배변" addLabel="배변 기록하기" color="text-bowel" className="bg-bowel-bg">
              <Value load={bowel} render={({ count }) => <Count value={count} unit="회" />} />
            </Column>
          )}
          {medicationPerm.canView && (
            <Column detailTo="/record/medication" addTo={medicationPerm.canEdit ? '/record' : null} icon="medication" label="복약" addLabel="오늘 복약 체크하기" color="text-med" className="bg-med-bg">
              <Value
                load={medication}
                render={({ taken, total }) =>
                  total === 0 ? <Empty note="약 없음" /> : <Count value={taken} unit={`/ ${total}`} />
                }
              />
            </Column>
          )}
        </div>
      )}

      {bowel.status === 'ready' && bowel.value.bleeding > 0 && (
        <p className="flex min-h-11 items-center gap-2 rounded-control bg-blood-bg px-3 text-body">
          <Icon name="water_drop" size={18} filled className="flex-none text-blood" />
          <span>
            <b className="font-semibold text-blood">혈변 {bowel.value.bleeding}회</b> 기록됨
          </span>
          {bowel.value.lastBleedingTime && (
            <span className="ml-auto text-label text-gray-500 tabular-nums">마지막 {bowel.value.lastBleedingTime}</span>
          )}
        </p>
      )}

      {sleepPerm.canView && <DailyRow to={SLEEP_PATH} icon="bedtime" label="수면" load={sleep} format={formatSleep} />}
      {weightPerm.canView && (
        <DailyRow to={WEIGHT_PATH} icon="monitor_weight" label="체중" load={weight} format={(kg) => `${formatWeight(kg)}kg`} />
      )}
    </section>
  )
}

/**
 * 하루 한 값 한 줄 (수면·체중): rounded-control, gray-100 면, min-h-11. 카테고리 색이 없어 회색 면으로 둔다.
 * 아이콘 + 이름 + 오른쪽 값("7시간 30분" / "기록 없음" / "불러오지 못함") + ›. 줄 전체가 그 기록 화면 링크.
 */
function DailyRow({ to, icon, label, load, format }: { to: string; icon: string; label: string; load: Load<number | null>; format: (value: number) => string }) {
  const valueText = load.status === 'ready' ? (load.value === null ? '기록 없음' : format(load.value)) : load.status === 'error' ? '불러오지 못함' : null
  return (
    <Link
      to={to}
      aria-label={`${label} ${valueText ?? '불러오는 중'}, 자세히 보기`}
      className="flex min-h-11 items-center gap-2 rounded-control bg-gray-100 pr-2 pl-3 text-body focus-ring"
    >
      <Icon name={icon} size={18} className="flex-none text-gray-700" />
      <span className="font-semibold text-gray-700">{label}</span>
      <span className="ml-auto flex items-center">
        {load.status === 'loading' ? (
          <span className="block h-4 w-16 animate-pulse rounded-control bg-white/70" />
        ) : load.status === 'ready' && load.value !== null ? (
          <b className="font-bold text-ink tabular-nums">{valueText}</b>
        ) : (
          <span className="text-label font-semibold text-gray-500">{valueText}</span>
        )}
      </span>
      <Icon name="chevron_right" size={18} className="flex-none text-gray-400" />
    </Link>
  )
}

function Value<T>({ load, render }: { load: Load<T>; render: (value: T) => ReactNode }) {
  if (load.status === 'loading') {
    return <span className="block h-6 w-10 animate-pulse rounded-control bg-white/70" aria-label="불러오는 중" />
  }
  if (load.status === 'error') return <Empty note="불러오지 못함" />
  return render(load.value)
}

interface ColumnProps {
  /** 칸 윗줄을 누르면 갈 상세 화면 */
  detailTo: string
  /** ＋를 누르면 갈 곳 (입력 화면 또는 기록 탭). null이면 ＋를 두지 않는다(보호자, '보기만') */
  addTo: string | null
  icon: string
  label: string
  /** ＋ 버튼의 화면 낭독기용 이름 (예: "식사 기록하기") */
  addLabel: string
  color: string
  className: string
  children: ReactNode
}

/**
 * 카테고리 칸 (rounded-control, p-3, 높이는 내용만큼).
 * - 윗줄: 아이콘 + 이름 + › — 칸 위쪽 44px 전체가 상세 화면 링크.
 * - 아랫줄: 수치 + 오른쪽 ＋(흰 원 28px, 누르는 영역 44px) — 바로 기록.
 */
function Column({ detailTo, addTo, icon, label, addLabel, color, className, children }: ColumnProps) {
  const formLinkState = useRecordFormLinkState()
  return (
    <div className={`flex flex-col rounded-control px-3 pt-3 pb-3.5 ${className}`}>
      <Link
        to={detailTo}
        aria-label={`${label} 자세히 보기`}
        className={`-mx-3 -mt-3 -mb-1.5 flex min-h-11 items-center gap-1 rounded-t-control px-3 text-label font-semibold focus-ring ${color}`}
      >
        <Icon name={icon} size={16} />
        {label}
        <Icon name="chevron_right" size={16} className="ml-auto" />
      </Link>
      <div className="flex h-7 items-center justify-between gap-1">
        {children}
        {addTo !== null && (
          <Link
            to={addTo}
            state={addTo.startsWith('/record/') ? formLinkState : undefined}
            aria-label={addLabel}
            className="-my-2 -mr-2 flex h-11 w-11 flex-none items-center justify-center rounded-full focus-ring"
          >
            <span className="flex h-7 w-7 items-center justify-center rounded-full border border-gray-200 bg-white text-ink">
              <Icon name="add" size={18} />
            </span>
          </Link>
        )}
      </div>
    </div>
  )
}

/** 숫자와 단위를 같은 크기(18/700)로 쓴다. */
function Count({ value, unit }: { value: number; unit: string }) {
  return (
    <span className="text-heading font-bold tabular-nums">
      {value}
      {unit.startsWith('/') ? ` ${unit}` : unit}
    </span>
  )
}

/** 값이 없을 때: 숫자 자리(18px 줄 높이)에 한 줄 안내. 세 칸 높이가 같게 유지된다. */
function Empty({ note }: { note: string }) {
  return <span className="flex h-7 items-center text-label font-semibold whitespace-nowrap text-gray-500">{note}</span>
}
