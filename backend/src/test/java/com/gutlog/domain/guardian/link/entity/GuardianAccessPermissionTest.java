package com.gutlog.domain.guardian.link.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 공개 범위 3단계 × 읽기/쓰기 판단 단위 테스트 (G07, design.md 3.3).
 * PRIVATE는 아무것도, VIEW는 읽기만, EDIT는 읽기와 쓰기를 할 수 있다.
 */
class GuardianAccessPermissionTest {

	@ParameterizedTest(name = "{0} + {1} → {2}")
	@CsvSource({
			"PRIVATE, READ,  false",
			"PRIVATE, WRITE, false",
			"VIEW,    READ,  true",
			"VIEW,    WRITE, false",
			"EDIT,    READ,  true",
			"EDIT,    WRITE, true"
	})
	@DisplayName("공개 범위와 요청 종류에 따라 허용 여부가 정해진다")
	void allows(GuardianAccess access, AccessMode mode, boolean expected) {
		assertThat(access.allows(mode)).isEqualTo(expected);
	}

	@Test
	@DisplayName("모든 조합 - 공개 범위와 요청 종류의 조합이 빠짐없이 표와 같다")
	void allCombinations() {
		Map<GuardianAccess, Map<AccessMode, Boolean>> expected = Map.of(
				GuardianAccess.PRIVATE, Map.of(AccessMode.READ, false, AccessMode.WRITE, false),
				GuardianAccess.VIEW, Map.of(AccessMode.READ, true, AccessMode.WRITE, false),
				GuardianAccess.EDIT, Map.of(AccessMode.READ, true, AccessMode.WRITE, true));

		// 값이 새로 생기면 표에 없어서 실패한다
		assertThat(expected).containsOnlyKeys(GuardianAccess.values());
		for (GuardianAccess access : GuardianAccess.values()) {
			assertThat(expected.get(access)).containsOnlyKeys(AccessMode.values());
			for (AccessMode mode : AccessMode.values()) {
				assertThat(access.allows(mode))
						.as("%s + %s", access, mode)
						.isEqualTo(expected.get(access).get(mode));
			}
		}
	}

	@Test
	@DisplayName("EDIT는 VIEW가 할 수 있는 것을 모두 할 수 있다")
	void editIncludesView() {
		for (AccessMode mode : AccessMode.values()) {
			if (GuardianAccess.VIEW.allows(mode)) {
				assertThat(GuardianAccess.EDIT.allows(mode)).as(mode.name()).isTrue();
			}
		}
	}
}
