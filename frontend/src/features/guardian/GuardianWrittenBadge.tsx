import { Icon } from '../../components/Icon'

/**
 * "보호자 작성" 배지 — 마지막으로 저장한 사람이 보호자인 기록에 붙인다. (Q13·Q14, 해제 후에도 유지)
 * 환자 화면과 보호자 화면에 똑같이 보인다. 아이콘 + 문구로 알리고, 혈변(blood)과 겹치지 않게 sky 계열을 쓴다.
 * - label: 기본 "보호자 작성". 복약 회차처럼 덧붙일 말이 있으면 "보호자 작성 · 1회차"
 * - onTint: 이미 색 면인 카드(혈변 카드) 안에서는 흰 면 + 테두리로 묻히지 않게 한다.
 */
export function GuardianWrittenBadge({ label = '보호자 작성', onTint = false }: { label?: string; onTint?: boolean }) {
  return (
    <span
      className={
        'inline-flex w-fit flex-none items-center gap-1 rounded-full px-2 pt-[3px] pb-px text-label font-semibold text-sky-800 ' +
        (onTint ? 'border border-sky-100 bg-white' : 'bg-sky-50')
      }
    >
      <Icon name="supervisor_account" size={14} />
      {label}
    </span>
  )
}
