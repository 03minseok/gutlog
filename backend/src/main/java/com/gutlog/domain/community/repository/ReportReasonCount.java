package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.ReportReason;
import com.gutlog.domain.community.entity.ReportTargetType;

import java.time.LocalDateTime;

/**
 * 대상 하나의 한 사유에 대한 기각되지 않은(PENDING·ACCEPTED) 신고 집계.
 * CommunityReportRepository.countOpenByTargetAndReason의 결과 한 줄이다. (design.md 5.5)
 * pendingCount는 그중 PENDING의 수, lastReportId·lastReportedAt은 가장 최근 신고의 id와 시각이다.
 */
public record ReportReasonCount(
		ReportTargetType targetType,
		Long targetId,
		ReportReason reason,
		Long count,
		Long pendingCount,
		Long lastReportId,
		LocalDateTime lastReportedAt
) {
}
