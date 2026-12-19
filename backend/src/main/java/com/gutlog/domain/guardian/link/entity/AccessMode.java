package com.gutlog.domain.guardian.link.entity;

/**
 * 보호자 요청의 종류. 조회는 READ, 등록·수정·삭제·복용 체크는 WRITE다.
 * 음식 자동완성은 입력 화면에서만 쓰므로 WRITE로 확인한다. (design.md 3.3, Q12)
 */
public enum AccessMode {
	READ,
	WRITE
}
