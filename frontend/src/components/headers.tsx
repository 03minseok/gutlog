import type { ReactNode, Ref } from 'react'
import { Link } from 'react-router'
import { Icon } from './Icon'
import { IconButton } from './IconButton'

/**
 * 헤더 4종 + 띠 하나 (v3).
 * - TabHeader: 탭 화면 큰 제목 — 기록·통계·마이페이지 (홈은 인사말이 대신한다)
 * - PageHeader: 뒤로 + 제목 — 기록 상세·수면·체중·내 약 관리·보호자 연결·연결된 환자·회원가입
 * - FormHeader: 닫기 + 카테고리 아이콘 + 제목 + (수정이면) 삭제 — 기록·약 입력, 관리자 약 화면
 * - SheetHeader: 아래 시트 제목 + X
 * - OwnerBand: FormHeader 아래 "{환자}님의 기록으로 저장돼요" (보호자 '수정 가능')
 */

/** 22/700 왼쪽 정렬, 위 20 · 아래 12 */
export function TabHeader({ title, action }: { title: string; action?: ReactNode }) {
  return (
    <header className="flex items-center justify-between gap-2 px-4 pt-5 pb-3">
      <h1 className="text-title font-bold tracking-[-0.015em]">{title}</h1>
      {action}
    </header>
  )
}

interface PageHeaderProps {
  title: string
  /** 뒤로: 함수면 버튼, 문자열이면 그 주소로 가는 링크 */
  onBack: (() => void) | string
  /** 뒤로 버튼의 화면 낭독기 이름 (예: "마이페이지로 돌아가기") */
  backLabel?: string
  /** 오른쪽 동작 자리 (TextLink 등) */
  action?: ReactNode
}

/** 52px, 선 없음. 뒤로 44 + 제목 16/700 + 오른쪽 동작 */
export function PageHeader({ title, onBack, backLabel = '뒤로', action }: PageHeaderProps) {
  return (
    <header className="flex h-13 flex-none items-center gap-1 px-1.5">
      {typeof onBack === 'string' ? (
        <Link
          to={onBack}
          aria-label={backLabel}
          className="flex h-11 w-11 flex-none items-center justify-center rounded-control text-ink hover:bg-gray-100 focus-ring"
        >
          <Icon name="arrow_back_ios_new" size={20} />
        </Link>
      ) : (
        <IconButton icon="arrow_back_ios_new" size={20} label={backLabel} onClick={onBack} />
      )}
      <h1 className="min-w-0 truncate text-section font-bold">{title}</h1>
      {action && <div className="mr-1 ml-auto flex flex-none items-center">{action}</div>}
    </header>
  )
}

interface FormHeaderProps {
  title: string
  onClose: () => void
  /** 카테고리 아이콘 이름과 색 (예: restaurant · text-meal) */
  icon?: { name: string; color: string }
  /** 오른쪽 (수정 화면의 삭제) */
  action?: ReactNode
}

/** 52px + 아래 1px gray-200. 닫기 44 + 카테고리 아이콘 20 + 제목 16/700 + 오른쪽 삭제 */
export function FormHeader({ title, onClose, icon, action }: FormHeaderProps) {
  return (
    <header className="flex h-13 flex-none items-center gap-1 border-b border-gray-200 px-1.5">
      <IconButton icon="close" label="닫기" onClick={onClose} />
      {icon && <Icon name={icon.name} size={20} className={`flex-none ${icon.color}`} />}
      <h1 className="ml-1 min-w-0 truncate text-section font-bold">{title}</h1>
      {action}
    </header>
  )
}

interface SheetHeaderProps {
  title: string
  titleId: string
  onClose: () => void
  closeRef?: Ref<HTMLButtonElement>
  disabled?: boolean
}

/** 시트 위: 제목 16/700 + 오른쪽 X 44 */
export function SheetHeader({ title, titleId, onClose, closeRef, disabled }: SheetHeaderProps) {
  return (
    <header className="flex h-14 flex-none items-center justify-between pr-2 pl-5">
      <h2 id={titleId} className="text-section font-bold">
        {title}
      </h2>
      <IconButton ref={closeRef} icon="close" label="닫기" onClick={onClose} disabled={disabled} className="text-gray-700" />
    </header>
  )
}

/** FormHeader 바로 아래 sky-100 띠: person 18 + "{환자}님의 기록으로 저장돼요"(13 sky-800, 이름 700). 길면 한 줄로 자른다. */
export function OwnerBand({ name }: { name: string }) {
  return (
    <p className="flex flex-none items-center gap-1.5 bg-sky-100 px-4 py-2 text-label text-sky-800">
      <Icon name="person" size={18} className="flex-none" />
      <span className="min-w-0 truncate">
        <span className="font-bold">{name}</span>님의 기록으로 저장돼요
      </span>
    </p>
  )
}

/** 로고 자리: 앱 이름 첫 글자. 출시 전 이름이 바뀌면 여기 글자만 바꾼다. 48 · rounded-control · sky-100 면 */
export function LogoMark() {
  return (
    <div aria-hidden="true" className="flex h-12 w-12 items-center justify-center rounded-control bg-sky-100 text-heading font-bold text-ink">
      것
    </div>
  )
}
