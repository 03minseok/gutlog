import { Link } from 'react-router'
import { Icon } from './Icon'
import { useRecordFormLinkState } from './recordForm'

interface EmptyStateProps {
  message: string
  /** 동작 링크 주소. 없거나 null이면(보호자 '보기만', 검색 결과 없음 등) 문구만 */
  to?: string | null
  /** 동작 문구 ("식사 기록하기") — 앞에 ＋ 가 붙는다 */
  label?: string
  /** 큰 변형(통계 "준비 중"): 위 아이콘 32 + 제목 15/600 + 아래 설명 13 */
  icon?: string
  description?: string
}

/**
 * 빈 상태 상자 (v3에서 하나로): 점선 1px gray-300, radius 16, 흰 60% 면(gray-50 위든 카테고리 면 위든 같다), 가운데 15 gray-500.
 * - 동작이 있으면 아래 "＋ ○○ 기록하기"(15/600 sky-700, 44px). 링크 글자 위아래가 비어 있어서 위 12 · 아래 2 패딩으로 보이는 여백을 맞춘다.
 *   입력 화면으로 가는 링크라 닫으면 보던 화면으로 돌아온다.
 * - 문구만 있으면 위아래 12.
 * - 검색·필터 결과 없음, 그래프 빈 상태, 약 목록 빈 상태도 이 상자를 쓴다.
 */
export function EmptyState({ message, to, label, icon, description }: EmptyStateProps) {
  const formLinkState = useRecordFormLinkState()
  const box = 'rounded-card border border-dashed border-gray-300 bg-white/60 px-4 text-center'

  if (icon) {
    return (
      <div className={`flex flex-col items-center gap-2 py-8 ${box}`}>
        <Icon name={icon} size={32} className="text-gray-400" />
        <p className="text-body font-semibold text-gray-700">{message}</p>
        {description && <p className="text-label whitespace-pre-line text-gray-500">{description}</p>}
      </div>
    )
  }

  if (!to || !label) return <p className={`py-3 text-body text-gray-500 ${box}`}>{message}</p>

  return (
    <div className={`flex flex-col items-center pt-3 pb-0.5 text-body text-gray-500 ${box}`}>
      <p>{message}</p>
      <Link to={to} state={formLinkState} className="flex h-11 items-center gap-1 rounded-control px-2 font-semibold text-sky-700 focus-ring">
        <Icon name="add" size={18} />
        {label}
      </Link>
    </div>
  )
}
