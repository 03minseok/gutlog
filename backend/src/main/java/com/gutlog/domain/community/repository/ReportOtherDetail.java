package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.ReportTargetType;

/**
 * 사유가 기타(OTHER)인 기각되지 않은 신고의 상세 내용. 신고자는 담지 않는다.
 * CommunityReportRepository.findOpenOtherDetails의 결과 한 줄이다. (design.md 5.5)
 */
public record ReportOtherDetail(
		ReportTargetType targetType,
		Long targetId,
		String detail
) {
}
