import { CheckRow } from '../../components/CheckRow'
import { TERMS, type Agreements } from './terms'

interface TermsAgreementProps {
  value: Agreements
  onChange: (value: Agreements) => void
}

/**
 * 약관 동의 체크 UI. 동의 내역을 저장하는 API가 아직 없어서 서버에는 보내지 않는다. (CLAUDE.md)
 * 약관 문서가 없어서 시안의 상세 보기(chevron_right) 링크는 넣지 않았다.
 */
export function TermsAgreement({ value, onChange }: TermsAgreementProps) {
  const allOn = TERMS.every((term) => value[term.key])

  function toggleAll() {
    const next = !allOn
    onChange(Object.fromEntries(TERMS.map((term) => [term.key, next])) as Agreements)
  }

  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="mb-1.5 text-label font-semibold text-gray-700">약관 동의</legend>
      <div className="overflow-hidden rounded-control border-control border-gray-400">
        <CheckRow kind="main" checked={allOn} onChange={toggleAll} className="border-b border-gray-200">
          <span className="text-section font-bold">전체 동의</span>
        </CheckRow>
        <div className="flex flex-col py-1">
          {TERMS.map((term) => (
            <CheckRow key={term.key} checked={value[term.key]} onChange={(checked) => onChange({ ...value, [term.key]: checked })}>
              <span className={`font-semibold ${term.required ? 'text-gray-700' : 'text-gray-500'}`}>{term.required ? '[필수]' : '[선택]'}</span>{' '}
              {term.label}
            </CheckRow>
          ))}
        </div>
      </div>
    </fieldset>
  )
}
