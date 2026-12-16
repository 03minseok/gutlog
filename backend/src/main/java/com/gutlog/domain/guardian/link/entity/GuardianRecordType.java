package com.gutlog.domain.guardian.link.entity;

/**
 * 공개 범위를 따로 정하는 기록 종류. GuardianLink의 공개 범위 5칸과 하나씩 짝이 된다.
 * 내 약 관리는 MEDICATION의 공개 범위를 따른다. (design.md 3.3)
 */
public enum GuardianRecordType {
	MEAL,
	BOWEL,
	MEDICATION,
	WEIGHT,
	SLEEP
}
