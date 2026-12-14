import { useState } from 'react'
import { BottomSheet } from '../../components/BottomSheet'
import { Button } from '../../components/Button'
import { FieldHint } from '../../components/FieldHint'
import { Icon } from '../../components/Icon'

interface GuardianConsentSheetProps {
  guardianNickname: string
  /** 동의·저장 요청 중. 버튼과 체크를 막고, 닫기(X·Esc·바탕)도 막는다. */
  pending: boolean
  error: string | null
  /** 체크한 뒤 "동의하고 저장" */
  onAgree: () => void
  /** 닫기. 참조가 바뀌면 시트가 포커스를 다시 잡으므로 useCallback으로 넘긴다. */
  onClose: () => void
}

/**
 * 건강정보 공개 동의 시트. 문구는 docs/guardian/consent.md(문서 버전 CONSENT_DOCUMENT_VERSION)와 같다.
 * 환자가 이번 연결에서 처음으로 한 종류라도 '보기만'·'수정 가능'으로 저장할 때 띄운다. (design.md 8장, Q18-1)
 * [필수] 체크를 해야 "동의하고 저장"을 누를 수 있다. 취소하면 아무것도 저장하지 않는다.
 */
export function GuardianConsentSheet({ guardianNickname, pending, error, onAgree, onClose }: GuardianConsentSheetProps) {
  const [checked, setChecked] = useState(false)
  const name = `${guardianNickname}님`

  const items = [
    { term: '받는 사람', detail: `연결된 보호자 ${name}` },
    {
      term: '보여주는 정보',
      detail:
        "공개 범위에서 '보기만'·'수정 가능'으로 고른 종류(식사·배변·복약·체중·수면)의 기록. " +
        '배변 기록의 혈변 여부·통증·메모처럼 건강 상태가 담긴 정보가 포함돼요.',
    },
    {
      term: '목적',
      detail: `${name}이 내 장 건강 상태를 함께 살피고, 내가 '수정 가능'으로 고른 종류는 대신 기록할 수 있게 하기 위해`,
    },
    {
      term: '기간',
      detail: `공개 범위를 '비공개'로 바꾸거나 연결을 해제할 때까지. 바꾸는 즉시 ${name}은 볼 수 없어요.`,
    },
  ]

  return (
    <BottomSheet title={`건강정보를 ${name}에게 보여줄까요?`} onClose={onClose}>
      <div className="flex flex-col gap-4">
        <p className="text-body text-gray-700">
          공개 범위에서 고른 기록을 {name}이 볼 수 있게 돼요. 건강에 관한 정보라 동의를 받아요.
        </p>

        <dl className="flex flex-col rounded-card border border-gray-200 bg-white px-4">
          {items.map(({ term, detail }, i) => (
            <div key={term} className={`flex flex-col gap-1 py-3 ${i > 0 ? 'border-t border-gray-100' : ''}`}>
              <dt className="text-label font-semibold text-gray-500">{term}</dt>
              <dd className="text-body break-keep text-ink">{detail}</dd>
            </div>
          ))}
        </dl>

        <ul className="flex list-disc flex-col gap-1 pl-5 text-label break-keep text-gray-700">
          <li>'수정 가능'으로 고른 종류는 {name}이 기록을 추가·수정·삭제할 수 있고, 그 기록에는 '보호자 작성'이 표시돼요.</li>
          <li>동의하지 않아도 기록 기능은 그대로 쓸 수 있어요. 다만 기록을 {name}에게 보여줄 수 없어요.</li>
          <li>동의한 시각과 이 문서의 버전을 저장해요.</li>
        </ul>

        <button
          type="button"
          role="checkbox"
          aria-checked={checked}
          disabled={pending}
          onClick={() => setChecked((v) => !v)}
          className={`flex min-h-13 w-full items-center gap-2.5 rounded-control border border-gray-300 px-3.5 py-2.5 text-left ${checked ? 'bg-sky-100' : 'bg-white'}`}
        >
          <Icon name="check_circle" size={22} filled className={`flex-none ${checked ? 'text-sky-700' : 'text-gray-400'}`} />
          <span className="text-body break-keep text-ink">
            <span className="font-semibold text-gray-700">[필수]</span> 위 내용을 확인했고, 내 건강정보를 {name}에게
            보여주는 데 동의해요.
          </span>
        </button>

        {error && <FieldHint tone="error">{error}</FieldHint>}

        <div className="grid grid-cols-2 gap-2">
          <Button variant="secondary" onClick={onClose} disabled={pending}>
            취소
          </Button>
          <Button onClick={onAgree} disabled={!checked || pending}>
            {pending ? '저장 중…' : '동의하고 저장'}
          </Button>
        </div>
      </div>
    </BottomSheet>
  )
}
