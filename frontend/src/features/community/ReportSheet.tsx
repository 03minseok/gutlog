import { useCallback, useId, useRef, useState } from 'react'
import { communityApi, type ReportReason, type ReportTargetType } from '../../api/community'
import { messageOf } from '../../api/types'
import { BottomSheet } from '../../components/BottomSheet'
import { Button } from '../../components/Button'
import { Field } from '../../components/Field'
import { FieldHint } from '../../components/FieldHint'
import { TextArea } from '../../components/InputBox'
import { OptionList } from '../../components/OptionList'
import { REPORT_DETAIL_MAX, REPORT_REASONS } from './constants'

export interface ReportTarget {
  targetType: ReportTargetType
  targetId: number
}

interface ReportSheetProps {
  target: ReportTarget
  /** 닫기 (취소·X·Esc·바탕). 보내는 중에는 닫히지 않는다. */
  onClose: () => void
  /** 신고가 접수됐을 때. 시트는 부르는 쪽이 닫는다. */
  onReported: () => void
}

/**
 * 글·댓글 신고 시트 (design.md 5.4, D11).
 * 사유 5개 중 하나를 고르고, "기타"일 때만 상세 입력칸(1~200자, 앞뒤 공백을 지운 뒤)을 보인다. 다른 사유면 상세를 보내지 않는다.
 * 서버의 거절 문구(이미 신고함 409, 내 글 400, 볼 수 없는 대상 404)는 시트 안에 그대로 보인다.
 * 보내는 중에는 버튼·선택·닫기(X·Esc·바탕)를 막는다.
 */
export function ReportSheet({ target, onClose, onReported }: ReportSheetProps) {
  const labelId = useId()
  const [reason, setReason] = useState<ReportReason | null>(null)
  const [detail, setDetail] = useState('')
  const [sending, setSending] = useState(false)
  const [error, setError] = useState<string | null>(null)

  // 시트는 onClose 참조가 바뀌면 포커스를 다시 잡으므로, 보내는 중 막기는 ref로 하고 함수는 그대로 둔다.
  const sendingRef = useRef(false)
  const close = useCallback(() => {
    if (!sendingRef.current) onClose()
  }, [onClose])

  const isOther = reason === 'OTHER'
  const detailLength = detail.trim().length
  const detailOver = detailLength > REPORT_DETAIL_MAX
  const blocked =
    reason === null
      ? '신고 사유를 선택하세요'
      : isOther && detailLength === 0
        ? '신고 사유를 입력하세요'
        : isOther && detailOver
          ? `사유를 ${REPORT_DETAIL_MAX}자 이하로 줄여 주세요`
          : null

  async function submit() {
    if (blocked !== null || reason === null || sending) return
    sendingRef.current = true
    setSending(true)
    setError(null)
    try {
      await communityApi.report({ ...target, reason, ...(isOther ? { detail: detail.trim() } : {}) })
      sendingRef.current = false
      onReported()
    } catch (err) {
      sendingRef.current = false
      setSending(false)
      setError(messageOf(err, '신고하지 못했어요. 다시 시도해 주세요.'))
    }
  }

  return (
    <BottomSheet title={target.targetType === 'POST' ? '글 신고' : '댓글 신고'} onClose={close}>
      <div className="flex flex-col gap-4">
        <p id={labelId} className="text-body text-gray-700">
          신고 사유를 골라 주세요. 신고한 사람은 작성자에게 알려지지 않아요.
        </p>
        <div className={sending ? 'pointer-events-none' : undefined}>
          <OptionList
            options={REPORT_REASONS}
            value={reason}
            labelledBy={labelId}
            onChange={(value) => {
              setReason(value)
              setError(null)
            }}
          />
        </div>

        {isOther && (
          <Field
            label="사유"
            remaining={detailOver ? undefined : REPORT_DETAIL_MAX - detailLength}
            hint={
              detailOver && (
                <FieldHint tone="error">{`사유는 ${REPORT_DETAIL_MAX}자 이하로 입력해 주세요 (${detailLength - REPORT_DETAIL_MAX}자 초과)`}</FieldHint>
              )
            }
          >
            <TextArea
              value={detail}
              invalid={detailOver}
              rows={3}
              disabled={sending}
              placeholder="어떤 점이 문제인지 적어 주세요"
              onChange={(e) => {
                setDetail(e.target.value)
                setError(null)
              }}
            />
          </Field>
        )}

        {error && <FieldHint tone="error">{error}</FieldHint>}

        <div className="grid grid-cols-3 gap-2">
          <Button variant="secondary" onClick={close} disabled={sending}>
            취소
          </Button>
          <Button className="col-span-2" onClick={submit} disabled={blocked !== null || sending}>
            {sending ? '신고하는 중…' : (blocked ?? '신고하기')}
          </Button>
        </div>
      </div>
    </BottomSheet>
  )
}
