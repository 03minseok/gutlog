import { useRef, useState } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router'
import { messageOf } from '../../api/types'
import type { WeightRecord } from '../../api/weight'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { PageHeader } from '../../components/headers'
import { IconButton } from '../../components/IconButton'
import { DateRow, ListGroup } from '../../components/ListGroup'
import { SegmentedControl } from '../../components/SegmentedControl'
import { TrendBody } from '../../components/TrendBody'
import { useToast } from '../../components/toast/ToastContext'
import { addDays, formatDateWithDay, relativeDayLabel, todayParam } from '../../lib/date'
import { GuardianWrittenBadge } from '../guardian/GuardianWrittenBadge'
import { useRecordApi, useRecordOwnerName, useRecordPermission } from '../guardian/RecordOwnerContext'
import { DEFAULT_WEIGHT_PERIOD, WEIGHT_EMPTY_TEXT, WEIGHT_PERIODS, type WeightPeriod } from './constants'
import { useWeightRecords } from './useWeightRecords'
import { formatWeight } from './weight'
import { WeightChart } from './WeightChart'
import { WeightEntryForm } from './WeightEntryForm'

const isPeriod = (value: string | null): value is WeightPeriod => WEIGHT_PERIODS.some((p) => p.value === value)

/**
 * 체중 기록 (/weight, 기록 탭 체중 섹션·홈 체중 줄에서). 하단 탭 있음, gray-50 바탕. 수면 상세와 같은 구성이다.
 * 날짜를 지정해 등록·수정(날짜당 한 줄, 있으면 바뀜) → 기간별(7·30·90일) 추이 그래프 → 날짜별 목록(수정·삭제).
 * 기간은 주소 ?period= 에 둔다.
 */
export function WeightPage() {
  const { weight: weightApi } = useRecordApi()
  // 보호자가 환자 대신 기록하면 토스트 앞에 "{환자}님의 "를 붙인다
  const { prefix: ownerPrefix } = useRecordOwnerName()
  // 보호자가 '보기만'이면 입력칸과 날짜별 수정·삭제 버튼 없이 추이와 목록만 보여준다.
  const { canEdit } = useRecordPermission()('weight')
  const navigate = useNavigate()
  const location = useLocation()
  const { showToast } = useToast()
  const [searchParams, setSearchParams] = useSearchParams()
  const [today] = useState(todayParam)
  const [date, setDate] = useState(today)
  const [formRefresh, setFormRefresh] = useState(0)
  const [pendingDelete, setPendingDelete] = useState<WeightRecord | null>(null)
  const [deleting, setDeleting] = useState(false)
  const formRef = useRef<HTMLElement>(null)

  const requested = searchParams.get('period')
  const period: WeightPeriod = isPeriod(requested) ? requested : DEFAULT_WEIGHT_PERIOD
  const from = addDays(today, -(Number(period) - 1))
  const trend = useWeightRecords(from, today)
  const newestFirst = [...trend.records].reverse()

  // 앱 안에서 들어왔으면 history가 있다. (첫 화면의 key는 'default')
  const goBack = () => (location.key !== 'default' ? navigate(-1) : navigate('/record'))

  function changePeriod(next: WeightPeriod) {
    setSearchParams(next === DEFAULT_WEIGHT_PERIOD ? {} : { period: next }, { replace: true })
  }

  function editRecord(record: WeightRecord) {
    setDate(record.date)
    formRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }

  async function confirmDelete() {
    if (!pendingDelete || deleting) return
    setDeleting(true)
    try {
      await weightApi.remove(pendingDelete.date)
      showToast(`${ownerPrefix}체중 기록을 삭제했어요`)
    } catch (err) {
      showToast(messageOf(err, '삭제하지 못했어요. 다시 시도해 주세요.'))
    } finally {
      setDeleting(false)
      setPendingDelete(null)
      trend.reload()
      setFormRefresh((n) => n + 1)
    }
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="체중 기록" onBack={goBack} backLabel="뒤로 가기" />

      <div className="flex flex-col gap-4 px-4 pt-1 pb-6">
        {canEdit && (
          <section ref={formRef} aria-labelledby="weight-form-title" className="flex scroll-mt-3 flex-col gap-3 rounded-card border border-gray-200 bg-white p-4">
            <h2 id="weight-form-title" className="text-section font-bold">
              날짜를 지정해 기록
            </h2>
            <WeightEntryForm date={date} today={today} onDateChange={setDate} onSaved={trend.reload} refreshKey={formRefresh} />
          </section>
        )}

        <section aria-labelledby="weight-trend-title" className="flex flex-col gap-3 rounded-card border border-gray-200 bg-white p-4">
          <h2 id="weight-trend-title" className="text-section font-bold">
            추이
          </h2>
          <SegmentedControl label="기간" options={WEIGHT_PERIODS} value={period} onChange={changePeriod} />
          <TrendBody
            status={trend.status}
            count={trend.records.length}
            message={trend.message}
            onRetry={trend.reload}
            emptyText={WEIGHT_EMPTY_TEXT}
          >
            <WeightChart records={trend.records} from={from} to={today} />
            <TrendSummary records={trend.records} />
          </TrendBody>
        </section>

        {trend.status !== 'error' && newestFirst.length > 0 && (
          <section aria-labelledby="weight-list-title" className="flex flex-col gap-2">
            <h2 id="weight-list-title" className="px-1 text-label font-semibold text-gray-700">
              날짜별 기록 · {newestFirst.length}일
            </h2>
            <ListGroup>
              {newestFirst.map((record) => (
                <DateRow
                  key={record.date}
                  date={formatDateWithDay(record.date)}
                  relative={relativeDayLabel(record.date, today)}
                  badge={record.writtenByGuardian && <GuardianWrittenBadge />}
                  value={`${formatWeight(record.weight)}kg`}
                  actions={
                    canEdit && (
                      <>
                        <IconButton icon="edit" size={20} label={`${formatDateWithDay(record.date)} 체중 수정`} onClick={() => editRecord(record)} className="text-gray-700" />
                        <IconButton icon="delete" size={20} label={`${formatDateWithDay(record.date)} 체중 삭제`} onClick={() => setPendingDelete(record)} className="text-gray-700" />
                      </>
                    )
                  }
                />
              ))}
            </ListGroup>
          </section>
        )}
      </div>

      <ConfirmDialog
        open={pendingDelete !== null}
        title="체중 기록을 삭제할까요?"
        description={
          pendingDelete
            ? `${formatDateWithDay(pendingDelete.date)} ${formatWeight(pendingDelete.weight)}kg 기록을 삭제해요. 되돌릴 수 없어요.`
            : undefined
        }
        confirmLabel="삭제"
        pending={deleting}
        onConfirm={confirmDelete}
        onCancel={() => setPendingDelete(null)}
      />
    </div>
  )
}

/** 그래프 아래 한 줄: 기록 n일 · 최저 · 최고 · 처음 기록 대비 변화 */
function TrendSummary({ records }: { records: WeightRecord[] }) {
  const values = records.map((r) => r.weight)
  const change = values.length > 1 ? Math.round((values[values.length - 1] - values[0]) * 100) / 100 : null
  return (
    <p className="text-caption text-gray-500 tabular-nums">
      기록 {records.length}일 · 최저 {formatWeight(Math.min(...values))}kg · 최고 {formatWeight(Math.max(...values))}kg
      {change !== null && ` · 처음 기록 대비 ${change > 0 ? '+' : change < 0 ? '−' : '±'}${formatWeight(Math.abs(change))}kg`}
    </p>
  )
}
