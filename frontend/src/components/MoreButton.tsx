import { Icon } from './Icon'

/** 더보기 목록 버튼: "더보기 (N개) ⌄" / "접기 ⌃". h-11, rounded-control, 흰 70% 면, 13/600 gray-700, aria-expanded. */
export function MoreButton({ expanded, hiddenCount, controls, onToggle }: { expanded: boolean; hiddenCount: number; controls: string; onToggle: () => void }) {
  return (
    <button
      type="button"
      onClick={onToggle}
      aria-expanded={expanded}
      aria-controls={controls}
      className="flex h-11 items-center justify-center gap-0.5 rounded-control bg-white/70 text-label font-semibold text-gray-700 focus-ring"
    >
      {expanded ? '접기' : `더보기 (${hiddenCount}개)`}
      <Icon name={expanded ? 'expand_less' : 'expand_more'} size={18} />
    </button>
  )
}
