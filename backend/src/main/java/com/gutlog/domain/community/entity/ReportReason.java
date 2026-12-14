package com.gutlog.domain.community.entity;

/**
 * 신고 사유. 욕설·비방, 광고·도배, 잘못된 의료정보, 개인정보 노출, 기타 (Q16)
 * OTHER일 때만 상세 내용을 받는다. (D11)
 */
public enum ReportReason {
	ABUSE, SPAM, MISINFORMATION, PRIVACY, OTHER
}
