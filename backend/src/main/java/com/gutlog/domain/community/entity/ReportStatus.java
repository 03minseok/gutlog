package com.gutlog.domain.community.entity;

/**
 * 신고 처리 상태. 처리 대기, 숨김 확정, 기각 (design.md 2장 enum)
 * 자동 숨김은 대상의 PENDING 신고 수로 판단한다. (D10)
 */
public enum ReportStatus {
	//대기, 숨김확정, 기각
	PENDING, ACCEPTED, DISMISSED
}
