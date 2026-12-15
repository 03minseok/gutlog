package com.gutlog.domain.community.service;

import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.user.entity.Authority;
import com.gutlog.domain.user.entity.IbdType;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 게시판 × 역할 권한 판단 단위 테스트 (C03, design.md 3.1, D1).
 * 기대값은 design.md 3.1 표를 계산하지 않고 그대로 옮겨 적었다. 구현과 같은 논리를 테스트에서 다시 쓰지 않기 위해서다.
 * 사용자를 DB에서 읽는지(D2)는 CommunityBoardControllerTest가 확인한다.
 */
class CommunityAccessCheckerTest {

	private final CommunityAccessChecker checker = new CommunityAccessChecker();

	enum Action { READ, WRITE }

	/** 표의 열. 관리자 열은 역할 PATIENT인 관리자로 확인하고, 다른 역할은 adminFollowsAdminColumnWhateverRole에서 본다 */
	enum Column { PATIENT, GUARDIAN, OTHER, ADMIN }

	/**
	 * design.md 3.1 표. 열 순서는 PATIENT, GUARDIAN, OTHER, 관리자. O는 허용, X는 거부(404).
	 */
	private static final String[] TABLE = {
			"FREE     READ   O O O O",
			"FREE     WRITE  O O O O",
			"PATIENT  READ   O X X O",
			"PATIENT  WRITE  O X X O",
			"GUARDIAN READ   X O X O",
			"GUARDIAN WRITE  X O X O",
			"INFO     READ   O O O O",
			"INFO     WRITE  X X X O",
			"QUESTION READ   O O O O",
			"QUESTION WRITE  O O O O",
	};

	static Stream<Arguments> table() {
		List<Arguments> cases = new ArrayList<>();
		for (String row : TABLE) {
			String[] cells = row.trim().split("\\s+");
			BoardType board = BoardType.valueOf(cells[0]);
			Action action = Action.valueOf(cells[1]);
			for (Column column : Column.values()) {
				cases.add(Arguments.of(board, column, action, cells[2 + column.ordinal()].equals("O")));
			}
		}
		return cases.stream();
	}

	@Test
	@DisplayName("표 - 게시판 5개 × 열 4개 × 동작 2개, 40칸이 모두 있다")
	void tableHas40Cells() {
		assertThat(table()).hasSize(40);
		assertThat(Stream.of(TABLE).map(row -> row.trim().split("\\s+")[0]).distinct())
				.containsExactly("FREE", "PATIENT", "GUARDIAN", "INFO", "QUESTION");
	}

	@ParameterizedTest(name = "{0} 게시판 · {1} · {2} → {3}")
	@MethodSource("table")
	@DisplayName("권한 표 - 게시판 × 역할 × 읽기·글쓰기가 design.md 3.1과 같다")
	void matchesDesignTable(BoardType board, Column column, Action action, boolean expected) {
		User user = switch (column) {
			case PATIENT -> user(Role.PATIENT, Authority.USER);
			case GUARDIAN -> user(Role.GUARDIAN, Authority.USER);
			case OTHER -> user(Role.OTHER, Authority.USER);
			case ADMIN -> user(Role.PATIENT, Authority.ADMIN);
		};

		assertThat(judge(user, board, action)).isEqualTo(expected);
	}

	static Stream<Arguments> adminCases() {
		List<Arguments> cases = new ArrayList<>();
		for (Role role : Role.values()) {
			for (BoardType board : BoardType.values()) {
				for (Action action : Action.values()) {
					cases.add(Arguments.of(role, board, action));
				}
			}
		}
		return cases.stream();
	}

	@ParameterizedTest(name = "역할 {0}인 관리자 · {1} 게시판 · {2} → 허용")
	@MethodSource("adminCases")
	@DisplayName("관리자 - 역할이 PATIENT·GUARDIAN·OTHER 중 무엇이든 모든 게시판을 읽고 쓴다 (D1)")
	void adminFollowsAdminColumnWhateverRole(Role role, BoardType board, Action action) {
		assertThat(judge(user(role, Authority.ADMIN), board, action)).isTrue();
	}

	private boolean judge(User user, BoardType board, Action action) {
		return action == Action.READ ? checker.canRead(user, board) : checker.canWrite(user, board);
	}

	/** 회원가입으로는 관리자를 만들 수 없어 권한은 필드를 직접 바꾼다 */
	private static User user(Role role, Authority authority) {
		User user = User.create("user", "ENCODED", "닉네임", role, role == Role.PATIENT ? IbdType.CROHNS_DISEASE : null);
		ReflectionTestUtils.setField(user, "authority", authority);
		return user;
	}
}
