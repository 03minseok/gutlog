package com.gutlog.domain.guardian.link.entity;

/**
 * 기록 종류별 공개 범위. EDIT는 VIEW의 조회도 할 수 있다.
 */
public enum GuardianAccess {
	PRIVATE,
	VIEW,
	EDIT;

	// 이 공개 범위로 요청한 종류(읽기/쓰기)를 할 수 있는지 판단한다 (design.md 3.3, G07)
	public boolean allows(AccessMode mode) {
		return switch (this) {
			case PRIVATE -> false;
			case VIEW -> mode == AccessMode.READ;
			case EDIT -> true;
		};
	}
}
