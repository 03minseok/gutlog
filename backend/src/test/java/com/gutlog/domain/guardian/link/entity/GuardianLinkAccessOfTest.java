package com.gutlog.domain.guardian.link.entity;

import com.gutlog.domain.user.entity.IbdType;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 기록 종류별 공개 범위 꺼내기 단위 테스트 (G07, design.md 2장 guardian_link).
 * 한 종류만 다른 값으로 두어, 다른 종류의 칸을 읽으면 실패하게 한다.
 */
class GuardianLinkAccessOfTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 12, 0);

	private GuardianLink newLink() {
		User patient = User.create("patient", "ENCODED", "환자", Role.PATIENT, IbdType.CROHNS_DISEASE);
		User guardian = User.create("guardian", "ENCODED", "보호자", Role.GUARDIAN, null);
		return GuardianLink.create(patient, guardian, NOW);
	}

	/** 종류별 값을 받아 updateAccess의 순서(meal, bowel, medication, weight, sleep)로 넣는다. */
	private void apply(GuardianLink link, Map<GuardianRecordType, GuardianAccess> access) {
		link.updateAccess(
				access.get(GuardianRecordType.MEAL),
				access.get(GuardianRecordType.BOWEL),
				access.get(GuardianRecordType.MEDICATION),
				access.get(GuardianRecordType.WEIGHT),
				access.get(GuardianRecordType.SLEEP));
	}

	/** 대상 종류 × 대상 값 × 나머지 종류의 값(대상 값과 다른 것) */
	static Stream<Arguments> oneDifferent() {
		Stream.Builder<Arguments> builder = Stream.builder();
		for (GuardianRecordType type : GuardianRecordType.values()) {
			for (GuardianAccess target : GuardianAccess.values()) {
				for (GuardianAccess rest : GuardianAccess.values()) {
					if (rest != target) {
						builder.add(Arguments.of(type, target, rest));
					}
				}
			}
		}
		return builder.build();
	}

	@ParameterizedTest(name = "{0}만 {1}, 나머지는 {2}")
	@MethodSource("oneDifferent")
	@DisplayName("종류마다 자기 칸의 공개 범위를 돌려준다")
	void accessOf(GuardianRecordType type, GuardianAccess target, GuardianAccess rest) {
		Map<GuardianRecordType, GuardianAccess> access = new EnumMap<>(GuardianRecordType.class);
		for (GuardianRecordType t : GuardianRecordType.values()) {
			access.put(t, t == type ? target : rest);
		}
		GuardianLink link = newLink();
		apply(link, access);

		for (GuardianRecordType t : GuardianRecordType.values()) {
			assertThat(link.accessOf(t)).as(t.name()).isEqualTo(access.get(t));
		}
	}

	@Test
	@DisplayName("새 연결 - 모든 종류가 PRIVATE다 (Q8)")
	void defaultsPrivate() {
		GuardianLink link = newLink();

		for (GuardianRecordType type : GuardianRecordType.values()) {
			assertThat(link.accessOf(type)).as(type.name()).isEqualTo(GuardianAccess.PRIVATE);
		}
	}

	@Test
	@DisplayName("getter와 같은 값 - accessOf는 엔티티의 각 칸을 그대로 읽는다")
	void sameAsGetters() {
		GuardianLink link = newLink();
		link.updateAccess(GuardianAccess.EDIT, GuardianAccess.VIEW, GuardianAccess.PRIVATE,
				GuardianAccess.VIEW, GuardianAccess.EDIT);

		assertThat(link.accessOf(GuardianRecordType.MEAL)).isEqualTo(link.getMealAccess());
		assertThat(link.accessOf(GuardianRecordType.BOWEL)).isEqualTo(link.getBowelAccess());
		assertThat(link.accessOf(GuardianRecordType.MEDICATION)).isEqualTo(link.getMedicationAccess());
		assertThat(link.accessOf(GuardianRecordType.WEIGHT)).isEqualTo(link.getWeightAccess());
		assertThat(link.accessOf(GuardianRecordType.SLEEP)).isEqualTo(link.getSleepAccess());
	}
}
