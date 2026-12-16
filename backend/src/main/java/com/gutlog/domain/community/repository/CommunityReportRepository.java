package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.CommunityReport;
import com.gutlog.domain.community.entity.ReportStatus;
import com.gutlog.domain.community.entity.ReportTargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** 관리자 목록·처리용 메서드는 C08에서 추가한다. */
@Repository
public interface CommunityReportRepository extends JpaRepository<CommunityReport, Long> {

	/**
	 * 이 사람이 이 대상을 신고한 적이 있는지. 처리 상태와 관계없이 본다 (UNIQUE 제약과 같은 범위, Q17).
	 * 동시에 온 같은 사람의 신고는 대상 행 잠금으로 차례가 되어 여기서 걸린다. 그래도 지나가면 UNIQUE가 막는다 (6.2).
	 */
	boolean existsByReporterIdAndTargetTypeAndTargetId(Long reporterId, ReportTargetType targetType, Long targetId);

	/** 대상의 신고 중 status인 것의 수. 자동 숨김은 PENDING 수로 판단한다 (D10). */
	long countByTargetTypeAndTargetIdAndStatus(ReportTargetType targetType, Long targetId, ReportStatus status);
}
