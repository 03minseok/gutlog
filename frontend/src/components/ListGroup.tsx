import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { Icon } from './Icon'

/** 목록 묶음: 흰 카드 한 장(1px gray-200, rounded-card) 안에 줄을 쌓고 줄 사이 1px gray-200. MenuRow·DateRow를 넣는다. */
export function ListGroup({ children, label }: { children: ReactNode; label?: string }) {
  return (
    <ul aria-label={label} className="flex flex-col divide-y divide-gray-200 overflow-hidden rounded-card border border-gray-200 bg-white">
      {children}
    </ul>
  )
}

// 묶음(overflow-hidden) 안에서는 바깥 링이 잘리므로 안쪽에 그린다.
const INSET_FOCUS = 'focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-sky-700'

interface MenuRowProps {
  icon: string
  label: string
  /** 오른쪽 값 (13 gray-500, 예: 보호자 닉네임 · "없음") */
  value?: ReactNode
  /** 링크 주소. 없으면 버튼(onClick). 링크에도 onClick을 주면 이동하면서 함께 부른다(시트 닫기) */
  to?: string
  onClick?: () => void
  haspopup?: 'dialog'
}

/** 메뉴 한 줄: 아이콘 22 gray-700 + 이름 15/600 + 값 + › (min-h 52). 줄 전체를 누른다. */
export function MenuRow({ icon, label, value, to, onClick, haspopup }: MenuRowProps) {
  const style = `flex min-h-13 w-full items-center gap-3 px-4 py-3 text-left hover:bg-gray-50 ${INSET_FOCUS}`
  const content = (
    <>
      <Icon name={icon} size={22} className="flex-none text-gray-700" />
      <span className="min-w-0 flex-1 truncate text-body font-semibold text-ink">{label}</span>
      {value !== undefined && <span className="flex-none text-label text-gray-500">{value}</span>}
      <Icon name="chevron_right" size={20} className="flex-none text-gray-400" />
    </>
  )
  return (
    <li>
      {to !== undefined ? (
        <Link to={to} onClick={onClick} className={style}>
          {content}
        </Link>
      ) : (
        <button type="button" onClick={onClick} aria-haspopup={haspopup} className={style}>
          {content}
        </button>
      )}
    </li>
  )
}

interface DateRowProps {
  /** 날짜 글자 ("11월 17일 (화)") */
  date: string
  /** 옆 작은 글자 ("오늘", "어제") */
  relative?: string | null
  /** 날짜 아래 (보호자 작성 배지) */
  badge?: ReactNode
  /** 오른쪽 값 15/600 ink ("62.1kg", "7시간 30분") */
  value: string
  /** 수정·삭제 등 오른쪽 아이콘 버튼. 없으면(보호자 '보기만') 오른쪽 여백 16 */
  actions?: ReactNode
}

/** 날짜별 기록 한 줄 (체중·수면): min-h 56, 날짜 15 gray-700 + 상대 날짜 13 gray-500 / 오른쪽 값 + 버튼 */
export function DateRow({ date, relative, badge, value, actions }: DateRowProps) {
  return (
    <li className={`flex min-h-14 items-center gap-1 pl-4 ${actions ? 'pr-1' : 'pr-4'}`}>
      <span className="flex flex-1 flex-col items-start gap-1 py-2">
        <span className="text-body text-gray-700">
          {date}
          {relative && <span className="ml-1.5 text-label text-gray-500">{relative}</span>}
        </span>
        {badge}
      </span>
      <span className="mr-1 text-body font-semibold text-ink tabular-nums">{value}</span>
      {actions}
    </li>
  )
}
