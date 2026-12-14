/** 불러오는 중: 기록 카드 모양의 회색 막대(animate-pulse). 데이터가 와도 화면이 덜 출렁이게 자리만 잡는다. */
export function SkeletonCards({ count = 1, height = 'h-16' }: { count?: number; height?: string }) {
  return (
    <div role="status" aria-label="불러오는 중" className="flex flex-col gap-2">
      {Array.from({ length: count }, (_, i) => (
        <div key={i} className={`flex items-center gap-3 rounded-card border border-gray-200 bg-white px-4 ${height}`}>
          <span className="h-4 w-12 animate-pulse rounded-inner bg-gray-100" />
          <span className="h-4 flex-1 animate-pulse rounded-inner bg-gray-100" />
        </div>
      ))}
    </div>
  )
}
