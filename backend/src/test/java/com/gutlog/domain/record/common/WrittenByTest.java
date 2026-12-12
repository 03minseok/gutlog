package com.gutlog.domain.record.common;

import com.gutlog.domain.user.entity.IbdType;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * "보호자 작성" 판단 단위 테스트 (G08, design.md 2장 기존 테이블 변경, 4.4, Q13).
 * writtenByGuardian은 작성자가 NULL이 아니고 기록 주인과 다를 때만 true다.
 * 같은 사람이라도 JPA에서는 다른 객체(프록시 등)로 올 수 있어서, 같은 id의 다른 객체도 확인한다.
 */
class WrittenByTest {

	private static User user(long id, Role role) {
		IbdType ibdType = role == Role.PATIENT ? IbdType.ULCERATIVE_COLITIS : null;
		User user = User.create("user" + id, "ENCODED", "사용자" + id, role, ibdType);
		ReflectionTestUtils.setField(user, "id", id);
		return user;
	}

	private final User owner = user(1L, Role.PATIENT);

	@Test
	@DisplayName("작성자가 NULL(기존 행)이면 환자 작성이다")
	void nullWriter() {
		assertThat(WrittenBy.isGuardian(owner, null)).isFalse();
	}

	@Test
	@DisplayName("작성자가 기록 주인 자신이면 환자 작성이다")
	void ownerItself() {
		assertThat(WrittenBy.isGuardian(owner, owner)).isFalse();
	}

	@Test
	@DisplayName("작성자가 기록 주인과 같은 id의 다른 객체여도 환자 작성이다")
	void sameIdDifferentInstance() {
		User sameOwner = user(1L, Role.PATIENT);

		assertThat(sameOwner).isNotSameAs(owner);
		assertThat(WrittenBy.isGuardian(owner, sameOwner)).isFalse();
	}

	@Test
	@DisplayName("작성자가 기록 주인이 아닌 보호자면 보호자 작성이다")
	void guardianWriter() {
		assertThat(WrittenBy.isGuardian(owner, user(2L, Role.GUARDIAN))).isTrue();
	}

	@ParameterizedTest(name = "작성자 역할 {0}")
	@EnumSource(Role.class)
	@DisplayName("역할과 상관없이 기록 주인과 다른 사람이면 true다 (4.4: 주인과 다를 때)")
	void anyOtherUser(Role role) {
		assertThat(WrittenBy.isGuardian(owner, user(3L, role))).isTrue();
	}

	@Test
	@DisplayName("id가 큰 값이어도 값으로 비교한다 (Long 캐시 범위 밖)")
	void largeIds() {
		User bigOwner = user(100_000L, Role.PATIENT);

		assertThat(WrittenBy.isGuardian(bigOwner, user(100_000L, Role.PATIENT))).isFalse();
		assertThat(WrittenBy.isGuardian(bigOwner, user(100_001L, Role.GUARDIAN))).isTrue();
	}
}
