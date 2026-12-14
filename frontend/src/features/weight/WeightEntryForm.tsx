import { useEffect, useRef, useState, type FormEvent } from 'react'
import { messageOf } from '../../api/types'
import type { WeightRecord } from '../../api/weight'
import { Button } from '../../components/Button'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { FieldHint } from '../../components/FieldHint'
import { DateField } from '../../components/RecordFormScreen'
import { Field } from '../../components/Field'
import { Icon } from '../../components/Icon'
import { InputBox } from '../../components/InputBox'
import { NoticeBox } from '../../components/NoticeBox'
import { useToast } from '../../components/toast/ToastContext'
import { formatDateWithDay, isFutureDate, isValidDateParam, relativeDayLabel } from '../../lib/date'
import { GuardianWrittenBadge } from '../guardian/GuardianWrittenBadge'
import { useRecordApi, useRecordOwnerName } from '../guardian/RecordOwnerContext'
import { checkWeight, formatWeight, sanitizeWeightInput } from './weight'

interface WeightEntryFormProps {
  date: string
  today: string
  /** 주면 날짜 칸이 생겨 날짜를 고를 수 있다. 없으면 date로 고정(기록 탭: 보고 있는 날). */
  onDateChange?: (date: string) => void
  /** 저장이 끝나면 (목록·그래프 다시 받기) */
  onSaved: (record: WeightRecord) => void
  /** 그 날짜 기록이 있으면 아래에 "기록 삭제" 버튼을 둔다. (따로 삭제할 목록이 없는 기록 탭용) */
  allowDelete?: boolean
  /** 바깥에서 지운 뒤 이 값을 바꾸면 그 날짜 기록을 다시 확인한다. */
  refreshKey?: number
}

/**
 * 체중 입력 (날짜당 한 줄). 고른 날짜에 이미 기록이 있으면 그 값을 채워 두고, 저장하면 값이 바뀐다고 알려준다.
 * 입력 규칙은 백엔드와 같다: 1~300kg, 소수점 둘째 자리까지. 미래 날짜는 저장할 수 없다.
 */
export function WeightEntryForm({ date, today, onDateChange, onSaved, allowDelete = false, refreshKey = 0 }: WeightEntryFormProps) {
  return (
    <div className="flex flex-col gap-3">
      {onDateChange && <DateField label="날짜" date={date} maxDate={today} onChange={onDateChange} />}
      {/* 날짜가 바뀌거나 바깥에서 지우면 입력 상태를 처음부터 다시 시작한다. */}
      <WeightValueForm
        key={`${date}:${refreshKey}`}
        date={date}
        today={today}
        withDateField={!!onDateChange}
        allowDelete={allowDelete}
        onSaved={onSaved}
      />
    </div>
  )
}

interface WeightValueFormProps {
  date: string
  today: string
  withDateField: boolean
  allowDelete: boolean
  onSaved: (record: WeightRecord) => void
}

function WeightValueForm({ date, today, withDateField, allowDelete, onSaved }: WeightValueFormProps) {
  const { weight: weightApi } = useRecordApi()
  // 보호자가 환자 대신 기록하면 토스트 앞에 "{환자}님의 "를 붙인다
  const { prefix: ownerPrefix } = useRecordOwnerName()
  const { showToast } = useToast()
  const [text, setText] = useState('')
  const [touched, setTouched] = useState(false)
  const [existing, setExisting] = useState<WeightRecord | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [submitError, setSubmitError] = useState<string | null>(null)
  const [confirmingDelete, setConfirmingDelete] = useState(false)
  const [deleting, setDeleting] = useState(false)
  // 사용자가 먼저 고쳤으면, 늦게 온 기존 값으로 덮어쓰지 않는다.
  const editedRef = useRef(false)

  useEffect(() => {
    if (!isValidDateParam(date) || isFutureDate(date, today)) return
    let cancelled = false
    weightApi
      .listByPeriod(date, date)
      .then((records) => {
        if (cancelled) return
        const found = records[0] ?? null
        setExisting(found)
        if (found && !editedRef.current) setText(formatWeight(found.weight))
      })
      // 기존 값을 못 받아도 입력·저장은 할 수 있다. (저장은 덮어쓰기라 결과가 같다)
      .catch(() => {})
    return () => {
      cancelled = true
    }
  }, [date, today, weightApi])

  const check = checkWeight(text)
  const dateInvalid = !isValidDateParam(date) || isFutureDate(date, today)
  const unchanged = existing !== null && check.ok && check.value === existing.weight
  const showError = !check.ok && !check.empty && touched
  const busy = submitting || deleting

  const buttonLabel = (() => {
    if (submitting) return '저장 중…'
    if (dateInvalid) return '날짜를 확인하세요'
    if (!check.ok) return check.empty ? '체중을 입력하세요' : '체중을 확인하세요'
    if (unchanged) return '저장된 값과 같아요'
    return existing ? '바꾼 값 저장' : '저장'
  })()

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    setTouched(true)
    if (!check.ok || dateInvalid || unchanged || busy) return
    setSubmitting(true)
    setSubmitError(null)
    try {
      const saved = await weightApi.save(date, check.value)
      setExisting(saved)
      setText(formatWeight(saved.weight))
      editedRef.current = false
      showToast(`${ownerPrefix}체중을 저장했어요`)
      onSaved(saved)
    } catch (err) {
      setSubmitError(messageOf(err, '저장하지 못했어요. 다시 시도해 주세요.'))
    } finally {
      setSubmitting(false)
    }
  }

  async function confirmDelete() {
    if (!existing || busy) return
    setDeleting(true)
    try {
      await weightApi.remove(existing.date)
      setExisting(null)
      setText('')
      setTouched(false)
      editedRef.current = false
      showToast(`${ownerPrefix}체중 기록을 삭제했어요`)
    } catch (err) {
      showToast(messageOf(err, '삭제하지 못했어요. 다시 시도해 주세요.'))
    } finally {
      setDeleting(false)
      setConfirmingDelete(false)
    }
  }

  const dayName = relativeDayLabel(date, today)
  const existingHint = existing && (
    <>
      {existing.writtenByGuardian && <GuardianWrittenBadge />}
      <FieldHint>
        {dayName ?? formatDateWithDay(date)} {formatWeight(existing.weight)}kg 기록이 있어요. 저장하면 이 값으로 바뀌어요.
      </FieldHint>
    </>
  )

  return (
    <>
      <form onSubmit={handleSubmit} noValidate className="flex flex-col gap-3">
        <Field
          label={withDateField ? '체중 (kg)' : `${dayName ?? formatDateWithDay(date)} 체중 (kg)`}
          hint={showError ? <FieldHint tone="error">{check.message}</FieldHint> : existingHint || undefined}
        >
          <InputBox
            value={text}
            inputMode="decimal"
            autoComplete="off"
            placeholder="예: 62.35"
            invalid={showError}
            onChange={(e) => {
              editedRef.current = true
              setSubmitError(null)
              setText(sanitizeWeightInput(e.target.value))
            }}
            onBlur={() => setTouched(true)}
            inputClassName="tabular-nums"
          />
        </Field>
        {submitError && <NoticeBox>{submitError}</NoticeBox>}
        <Button type="submit" disabled={busy || dateInvalid || !check.ok || unchanged}>
          {buttonLabel}
        </Button>
        {allowDelete && existing && (
          <button
            type="button"
            onClick={() => setConfirmingDelete(true)}
            disabled={busy}
            className="-mt-1 flex h-11 items-center justify-center gap-1 self-center rounded-control px-3 text-label font-semibold text-gray-700 hover:bg-gray-100 focus-ring disabled:text-gray-400"
          >
            <Icon name="delete" size={18} />
            기록 삭제
          </button>
        )}
      </form>

      <ConfirmDialog
        open={confirmingDelete}
        title="체중 기록을 삭제할까요?"
        description={existing ? `${formatDateWithDay(existing.date)} ${formatWeight(existing.weight)}kg 기록을 삭제해요. 되돌릴 수 없어요.` : undefined}
        confirmLabel="삭제"
        pending={deleting}
        onConfirm={confirmDelete}
        onCancel={() => setConfirmingDelete(false)}
      />
    </>
  )
}
