import { useEffect, useId, useRef, type ReactNode } from 'react'
import { Icon } from './Icon'

interface BottomSheetProps {
  title: string
  onClose: () => void
  children: ReactNode
}

/**
 * 아래에서 올라오는 시트. (새 화면으로 넘어가지 않음)
 * - 바탕: ink 40% 막(눌러도 닫힘). 시트: 앱 폭(최대 430), 위 모서리 rounded-sheet, gray-50 면, 높이는 내용만큼(최대 화면 88%, 넘치면 안에서 스크롤).
 * - 헤더: 제목 16/700 + 오른쪽 X(44px). X·Esc·바탕을 누르면 그대로 닫힌다(닫힐 때 움직임 없음).
 * - 열리면 X에 포커스, 닫히면 연 버튼으로 포커스를 돌려준다. 떠 있는 동안 뒤 화면은 스크롤되지 않는다.
 * - 올라오는 움직임은 "움직임 줄이기" 설정이면 끈다(motion-safe).
 */
export function BottomSheet({ title, onClose, children }: BottomSheetProps) {
  const titleId = useId()
  const closeRef = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null
    closeRef.current?.focus()
    // html에 scrollbar-gutter가 있어 스크롤을 막아도 화면이 옆으로 밀리지 않는다.
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => {
      window.removeEventListener('keydown', onKey)
      document.body.style.overflow = overflow
      opener?.focus()
    }
  }, [onClose])

  return (
    <div className="fixed inset-0 z-40 flex items-end justify-center bg-ink/40 motion-safe:animate-fade-in" onClick={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        onClick={(e) => e.stopPropagation()}
        className="flex max-h-[88dvh] w-full max-w-[430px] flex-col rounded-t-sheet bg-gray-50 shadow-float motion-safe:animate-sheet-up"
      >
        <header className="flex h-14 flex-none items-center justify-between pr-2 pl-5">
          <h2 id={titleId} className="text-section font-bold">
            {title}
          </h2>
          <button
            ref={closeRef}
            type="button"
            onClick={onClose}
            aria-label="닫기"
            className="flex h-11 w-11 items-center justify-center rounded-control text-gray-700 hover:bg-gray-100"
          >
            <Icon name="close" size={22} />
          </button>
        </header>
        <div className="overflow-y-auto overscroll-contain px-4 pb-[max(24px,env(safe-area-inset-bottom))]">{children}</div>
      </div>
    </div>
  )
}
