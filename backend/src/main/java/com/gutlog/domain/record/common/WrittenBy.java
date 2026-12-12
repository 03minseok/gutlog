package com.gutlog.domain.record.common;

import com.gutlog.domain.user.entity.User;

import java.util.Objects;

/**
 * 기록의 "보호자 작성" 판단. 식사·배변·체중·수면·복용 기록·복용 일정이 함께 쓴다.
 * writer는 마지막으로 저장한 사람(last_written_by_id)이고, NULL이면 작성자 정보가 없던 기존 행이다.
 */
public final class WrittenBy {

	private WrittenBy() {
	}

	/** 기록 주인(owner)이 아닌 사람이 마지막으로 저장했는지 */
	// design.md 2장(기존 테이블 변경), 4.4, Q13
	public static boolean isGuardian(User owner, User writer) {
		if(writer==null) return false;
		return !Objects.equals(owner.getId(), writer.getId());
	}
}
