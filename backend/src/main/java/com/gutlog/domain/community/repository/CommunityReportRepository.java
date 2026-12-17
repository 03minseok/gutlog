package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.CommunityReport;
import com.gutlog.domain.community.entity.ReportStatus;
import com.gutlog.domain.community.entity.ReportTargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface CommunityReportRepository extends JpaRepository<CommunityReport, Long> {

	/**
	 * 이 사람이 이 대상을 신고한 적이 있는지. 처리 상태와 관계없이 본다 (UNIQUE 제약과 같은 범위, Q17).
	 * 동시에 온 같은 사람의 신고는 대상 행 잠금으로 차례가 되어 여기서 걸린다. 그래도 지나가면 UNIQUE가 막는다 (6.2).
	 */
	boolean existsByReporterIdAndTargetTypeAndTargetId(Long reporterId, ReportTargetType targetType, Long targetId);

	/** 대상의 신고 중 status인 것의 수. 자동 숨김은 PENDING 수로 판단한다 (D10). */
	long countByTargetTypeAndTargetIdAndStatus(ReportTargetType targetType, Long targetId, ReportStatus status);

	/**
	 * 대상의 신고 중 상태가 statuses에 드는 것. 관리자 처리(C08)가 상태를 바꿀 신고를 읽는다. (design.md 5.5)
	 * 대상 행을 잠근 뒤에 부른다. 같은 대상의 신고 접수도 그 행을 잠그므로, 읽은 뒤 새 신고가 끼어들지 않는다 (6.1).
	 */
	List<CommunityReport> findAllByTargetTypeAndTargetIdAndStatusIn(ReportTargetType targetType, Long targetId,
			Collection<ReportStatus> statuses);

	/**
	 * 기각되지 않은 신고(statuses에 PENDING·ACCEPTED를 넘긴다)를 대상·사유별로 한 번에 센다. 관리자 목록에 쓴다. (design.md 5.5)
	 * 서비스가 대상별로 다시 묶어 pendingCount·reasonCounts·lastReportedAt을 만든다.
	 */
	@Query("""
			select new com.gutlog.domain.community.repository.ReportReasonCount(
			    r.targetType, r.targetId, r.reason, count(r),
			    sum(case when r.status = com.gutlog.domain.community.entity.ReportStatus.PENDING then 1L else 0L end),
			    max(r.id), max(r.createdAt))
			from CommunityReport r
			where r.status in :statuses
			group by r.targetType, r.targetId, r.reason
			""")
	List<ReportReasonCount> countOpenByTargetAndReason(@Param("statuses") Collection<ReportStatus> statuses);

	/**
	 * 기각되지 않은(statuses) 기타 사유 신고의 상세 내용을 오래된 순으로 읽는다. 관리자 목록의 otherDetails에 쓴다. (design.md 5.5)
	 */
	@Query("""
			select new com.gutlog.domain.community.repository.ReportOtherDetail(r.targetType, r.targetId, r.detail)
			from CommunityReport r
			where r.status in :statuses
			  and r.reason = com.gutlog.domain.community.entity.ReportReason.OTHER
			order by r.id
			""")
	List<ReportOtherDetail> findOpenOtherDetails(@Param("statuses") Collection<ReportStatus> statuses);
}
