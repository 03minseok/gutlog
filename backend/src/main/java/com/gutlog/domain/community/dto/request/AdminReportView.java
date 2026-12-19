package com.gutlog.domain.community.dto.request;

/**
 * 관리자 신고 목록의 종류. GET /api/admin/community/reports?status=... (design.md 5.5)
 */
public enum AdminReportView {
	/** 처리 대기 신고가 있는 대상 */
	PENDING,
	/** 지금 숨겨져 있는 대상 (되살리기용) */
	HIDDEN
}
