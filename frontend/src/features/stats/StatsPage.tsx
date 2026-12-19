import { EmptyState } from '../../components/EmptyState'
import { TabHeader } from '../../components/headers'

/** 통계 탭. 분석은 v2 기능이라 지금은 "준비 중" 안내만 보여준다. 분석 API가 생기면 채운다. */
export function StatsPage() {
  return (
    <>
      <TabHeader title="통계" />
      <div className="px-4 pt-1 pb-6">
        <EmptyState
          icon="bar_chart"
          message="통계는 준비 중이에요"
          description={"지금처럼 식사·배변·복약을 기록해 두면,\n쌓인 기록으로 분석해 드릴게요."}
        />
      </div>
    </>
  )
}
