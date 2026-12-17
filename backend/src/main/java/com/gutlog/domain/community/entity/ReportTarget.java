package com.gutlog.domain.community.entity;

import java.time.LocalDateTime;

/**
 * 신고 대상(글·댓글)의 숨김 상태. 관리자 처리(C08)가 대상 종류와 관계없이 숨기고 풀 수 있게 한다. (design.md 5.5)
 */
public interface ReportTarget {

	boolean isHidden();

	/** 숨긴다. 이미 숨겨져 있으면 처음 숨긴 시각을 그대로 둔다. */
	void hide(LocalDateTime now);

	/** 숨김을 푼다. */
	void unhide();
}
