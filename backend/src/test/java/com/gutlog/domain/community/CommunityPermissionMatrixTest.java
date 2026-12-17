package com.gutlog.domain.community;

import com.gutlog.domain.community.support.CommunityTestApi;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static com.gutlog.domain.community.support.CommunityTestApi.body;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 커뮤니티 API 전체 권한 통합 테스트 (C09, design.md 3장·4장·6.3, D1, D2, D8, Q4, Q6).
 * 기대값은 design.md의 3.1 표와 4장 표를 이 파일에 그대로 옮겨 적은 것이다. CommunityAccessChecker로 기대값을 계산하지 않는다
 * (구현이 틀리면 기대값도 같이 틀려 테스트가 통과하므로).
 * 거부(404)는 없는 id로 보낸 같은 요청과 본문까지 같은지, 그리고 DB가 그대로인지 본다. 존재 여부가 새지 않아야 한다 (Q4).
 *
 * 계정은 클래스에서 한 번만 만든다 (가입·로그인이 느려서). 글·댓글·신고는 테스트마다 지우고, 테스트가 바꾼 역할·권한도 테스트마다 되돌린다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CommunityPermissionMatrixTest {

	private static final long MISSING_ID = 999_999_999L;
	private static final String MSG_BOARD = "게시판을 찾을 수 없습니다.";
	private static final String MSG_HIDDEN = "숨겨진 글이나 댓글에는 할 수 없는 작업입니다.";
	private static final String MSG_SELF = "내 글이나 댓글은 신고할 수 없습니다.";
	private static final List<String> BOARDS = List.of("FREE", "PATIENT", "GUARDIAN", "INFO", "QUESTION");

	/** 표의 열 순서와 같다. 보호자는 환자와 연결하지 않는다 (Q6) */
	enum Actor {
		PATIENT("c09patient", "c9pat", "PATIENT", "USER"),
		GUARDIAN("c09guard", "c9grd", "GUARDIAN", "USER"),
		OTHER("c09other", "c9oth", "OTHER", "USER"),
		/** 역할은 가장 제한이 많은 OTHER로 둔다. 결과가 역할이 아니라 관리자 권한에서 나오는지 본다 (3.1, D1) */
		ADMIN("c09admin", "c9adm", "OTHER", "ADMIN");

		final String username;
		final String nickname;
		final String role;
		final String authority;

		Actor(String username, String nickname, String role, String authority) {
			this.username = username;
			this.nickname = nickname;
			this.role = role;
			this.authority = authority;
		}
	}

	/**
	 * design.md 3.1 권한 표. O는 됨, X는 404.
	 * "읽기"는 읽기·댓글(답글·신고 포함, Q15), "글쓰기"는 새 글 작성이다.
	 */
	private static final String TABLE_3_1 = """
			게시판     동작    PATIENT  GUARDIAN  OTHER  ADMIN
			FREE      읽기    O        O         O      O
			FREE      글쓰기  O        O         O      O
			PATIENT   읽기    O        X         X      O
			PATIENT   글쓰기  O        X         X      O
			GUARDIAN  읽기    X        O         X      O
			GUARDIAN  글쓰기  X        O         X      O
			INFO      읽기    O        O         O      O
			INFO      글쓰기  X        X         X      O
			QUESTION  읽기    O        O         O      O
			QUESTION  글쓰기  O        O         O      O
			""";

	private static final Map<String, Boolean> PERMISSION = new HashMap<>();

	static {
		for (List<String> row : rows(TABLE_3_1)) {
			for (Actor actor : Actor.values()) {
				PERMISSION.put(row.get(0) + row.get(1) + actor, row.get(2 + actor.ordinal()).equals("O"));
			}
		}
	}

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;

	CommunityTestApi api;
	final Map<Actor, String> tokens = new EnumMap<>(Actor.class);
	/** 게시판 5개에 모두 쓸 수 있는 관리자. 남의 글·댓글은 이 사람이 쓴다 */
	String writer;
	/** 관리자 API 확인용 신고를 넣는 관리자 */
	String reporter;

	@BeforeAll
	void createAccounts() throws Exception {
		api = new CommunityTestApi(mockMvc, jdbc);
		deleteOwnUsers();
		for (Actor actor : Actor.values()) {
			tokens.put(actor, actor.authority.equals("ADMIN")
					? api.signupAdminAndLogin(actor.username, actor.nickname, actor.role)
					: api.signupAndLogin(actor.username, actor.nickname, actor.role));
		}
		writer = api.signupAdminAndLogin("c09writer", "c9wrt", "PATIENT");
		reporter = api.signupAdminAndLogin("c09report", "c9rpt", "GUARDIAN");
	}

	@AfterEach
	void resetData() {
		api.deleteCommunityRows();
		for (Actor actor : Actor.values()) {
			api.setRole(actor.username, actor.role);
			api.setAuthority(actor.username, actor.authority);
		}
	}

	@AfterAll
	void deleteAccounts() {
		deleteOwnUsers();
	}

	/** 이 클래스의 계정만 지운다. 이전 실행이 중간에 멈춰 남은 계정도 지운다 */
	private void deleteOwnUsers() {
		api.deleteCommunityRows();
		jdbc.update("delete from users where username like 'c09%'");
	}

	// ======================================================================
	// 1. 게시판 5개 × 사용자 4종 × 동작 (3.1)
	// ======================================================================

	@Nested
	@DisplayName("게시판 × 사용자 × 동작 (3.1, D1, D2, Q4)")
	class BoardByActor {

		static Stream<Arguments> boardsAndActors() {
			return BOARDS.stream().flatMap(board -> Arrays.stream(Actor.values()).map(actor -> Arguments.of(board, actor)));
		}

		// ---- 게시판·글 읽기 ----

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("게시판 목록: 읽을 수 있는 게시판만 나오고 canWrite가 표와 같다")
		void boardList(String board, Actor actor) throws Exception {
			String body = body(api.boards(tokens.get(actor)).andExpect(status().isOk()));

			List<Boolean> canWrite = JsonPath.read(body, "$.data[?(@.board == '" + board + "')].canWrite");
			if (canRead(board, actor)) {
				assertThat(canWrite).containsExactly(canWrite(board, actor));
			} else {
				assertThat(canWrite).isEmpty();
			}
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("글 목록: 읽을 수 있으면 남의 글이 보이고, 없으면 404 게시판 없음")
		void postList(String board, Actor actor) throws Exception {
			Long postId = writersPost(board);

			ResultActions result = api.posts(tokens.get(actor), board);

			if (canRead(board, actor)) {
				result.andExpect(status().isOk());
				assertThat(ids(body(result), "$.data.posts[*].id")).containsExactly(postId);
			} else {
				expectError(result, 404, MSG_BOARD);
			}
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("글 상세")
		void postDetail(String board, Actor actor) throws Exception {
			Long postId = writersPost(board);
			String token = tokens.get(actor);

			if (canRead(board, actor)) {
				api.postDetail(token, postId).andExpect(status().isOk())
						.andExpect(jsonPath("$.data.id").value(postId))
						.andExpect(jsonPath("$.data.board").value(board));
			} else {
				expectNotFoundLikeMissing(id -> api.postDetail(token, id), postId);
			}
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("댓글 목록")
		void commentList(String board, Actor actor) throws Exception {
			Long postId = writersPost(board);
			Long commentId = writersComment(postId);
			String token = tokens.get(actor);

			if (canRead(board, actor)) {
				String body = body(api.comments(token, postId).andExpect(status().isOk()));
				assertThat(ids(body, "$.data[*].id")).containsExactly(commentId);
			} else {
				expectNotFoundLikeMissing(id -> api.comments(token, id), postId);
			}
		}

		// ---- 남의 글에 쓰기: 읽을 수 있으면 된다 (Q15) ----

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("남의 글에 댓글 작성")
		void createComment(String board, Actor actor) throws Exception {
			Long postId = writersPost(board);
			String token = tokens.get(actor);

			if (canRead(board, actor)) {
				Long commentId = api.idOf(api.createComment(token, postId, null));
				Map<String, Object> row = api.commentRow(commentId);
				assertThat(((Number) row.get("POST_ID")).longValue()).isEqualTo(postId);
				assertThat(((Number) row.get("AUTHOR_ID")).longValue()).isEqualTo(api.userId(actor.username));
			} else {
				expectNotFoundLikeMissing(id -> api.createComment(token, id, null), postId);
			}
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("남의 댓글에 답글 작성")
		void createReply(String board, Actor actor) throws Exception {
			Long postId = writersPost(board);
			Long parentId = writersComment(postId);
			String token = tokens.get(actor);

			if (canRead(board, actor)) {
				Long replyId = api.idOf(api.createComment(token, postId, parentId));
				assertThat(((Number) api.commentRow(replyId).get("PARENT_ID")).longValue()).isEqualTo(parentId);
			} else {
				expectNotFoundLikeMissing(id -> api.createComment(token, id, parentId), postId);
			}
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("남의 글 신고")
		void reportPost(String board, Actor actor) throws Exception {
			Long postId = writersPost(board);
			String token = tokens.get(actor);

			if (canRead(board, actor)) {
				api.report(token, "POST", postId).andExpect(status().isOk());
				assertReportedBy("POST", postId, actor);
			} else {
				expectNotFoundLikeMissing(id -> api.report(token, "POST", id), postId);
			}
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("남의 댓글 신고")
		void reportComment(String board, Actor actor) throws Exception {
			Long commentId = writersComment(writersPost(board));
			String token = tokens.get(actor);

			if (canRead(board, actor)) {
				api.report(token, "COMMENT", commentId).andExpect(status().isOk());
				assertReportedBy("COMMENT", commentId, actor);
			} else {
				expectNotFoundLikeMissing(id -> api.report(token, "COMMENT", id), commentId);
			}
		}

		// ---- 새 글 쓰기: 글쓰기 권한 ----

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("글쓰기: 글쓰기 권한이 없으면 404 게시판 없음이고 글이 생기지 않는다")
		void createPost(String board, Actor actor) throws Exception {
			String before = api.snapshot();

			ResultActions result = api.createPost(tokens.get(actor), board);

			if (canWrite(board, actor)) {
				result.andExpect(status().isOk()).andExpect(jsonPath("$.data.board").value(board));
			} else {
				expectError(result, 404, MSG_BOARD);
				assertThat(api.snapshot()).isEqualTo(before);
			}
		}

		// ---- 남의 글·댓글 수정·삭제: 관리자도 404 (3.2) ----

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("남의 글 수정은 누구든 404")
		void updateOthersPost(String board, Actor actor) throws Exception {
			Long postId = writersPost(board);
			String token = tokens.get(actor);

			expectNotFoundLikeMissing(id -> api.updatePost(token, id), postId);
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("남의 글 삭제는 누구든 404")
		void deleteOthersPost(String board, Actor actor) throws Exception {
			Long postId = writersPost(board);
			String token = tokens.get(actor);

			expectNotFoundLikeMissing(id -> api.deletePost(token, id), postId);
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("남의 댓글 수정은 누구든 404")
		void updateOthersComment(String board, Actor actor) throws Exception {
			Long commentId = writersComment(writersPost(board));
			String token = tokens.get(actor);

			expectNotFoundLikeMissing(id -> api.updateComment(token, id), commentId);
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("남의 댓글 삭제는 누구든 404")
		void deleteOthersComment(String board, Actor actor) throws Exception {
			Long commentId = writersComment(writersPost(board));
			String token = tokens.get(actor);

			expectNotFoundLikeMissing(id -> api.deleteComment(token, id), commentId);
		}

		// ---- 내 글·댓글 수정·삭제: 지금 읽을 수 있는 게시판이면 된다 (3.2, 2026-12-18 결정. 역할·권한은 요청마다 DB로 본다, D2) ----
		// 읽을 수 없는 게시판의 내 글은 DB에서 역할·권한이 바뀌었을 때만 생긴다. 잠시 관리자로 바꿔 쓰고 되돌려 그 상황을 만든다

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("내 글 수정: 지금 읽을 수 있는 게시판이면 되고, 아니면 404 (정보 게시판은 글쓰기 권한이 없어도 된다, 2026-12-18 결정)")
		void updateOwnPost(String board, Actor actor) throws Exception {
			Long postId = ownPost(actor, board);
			String token = tokens.get(actor);

			if (canRead(board, actor)) {
				api.updatePost(token, postId).andExpect(status().isOk())
						.andExpect(jsonPath("$.data.title").value("고친 제목"));
			} else {
				expectNotFoundLikeMissing(id -> api.updatePost(token, id), postId);
			}
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("내 글 삭제: 지금 읽을 수 있는 게시판이면 되고, 아니면 404")
		void deleteOwnPost(String board, Actor actor) throws Exception {
			Long postId = ownPost(actor, board);
			String token = tokens.get(actor);

			if (canRead(board, actor)) {
				api.deletePost(token, postId).andExpect(status().isOk());
				assertThat(api.postRow(postId).get("DELETED_AT")).isNotNull();
			} else {
				expectNotFoundLikeMissing(id -> api.deletePost(token, id), postId);
			}
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("내 댓글 수정: 지금 읽을 수 있는 게시판이면 되고, 아니면 404")
		void updateOwnComment(String board, Actor actor) throws Exception {
			Long commentId = ownComment(actor, writersPost(board));
			String token = tokens.get(actor);

			if (canRead(board, actor)) {
				api.updateComment(token, commentId).andExpect(status().isOk())
						.andExpect(jsonPath("$.data.content").value("고친 댓글"));
			} else {
				expectNotFoundLikeMissing(id -> api.updateComment(token, id), commentId);
			}
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("내 댓글 삭제: 지금 읽을 수 있는 게시판이면 되고, 아니면 404")
		void deleteOwnComment(String board, Actor actor) throws Exception {
			Long commentId = ownComment(actor, writersPost(board));
			String token = tokens.get(actor);

			if (canRead(board, actor)) {
				api.deleteComment(token, commentId).andExpect(status().isOk());
				assertThat(api.commentRow(commentId).get("DELETED_AT")).isNotNull();
			} else {
				expectNotFoundLikeMissing(id -> api.deleteComment(token, id), commentId);
			}
		}

		// ---- 관리자 신고 API: 게시판과 관계없이 관리자만 (3.2, 5.5) ----

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("관리자 신고 목록: 관리자는 어느 게시판의 대상이든 보고, 일반 사용자는 403")
		void adminList(String board, Actor actor) throws Exception {
			Long postId = reportedPost(board);
			String before = api.snapshot();

			ResultActions result = api.adminReports(tokens.get(actor), "PENDING");

			if (actor == Actor.ADMIN) {
				result.andExpect(status().isOk())
						.andExpect(jsonPath("$.data[0].targetType").value("POST"))
						.andExpect(jsonPath("$.data[0].targetId").value(postId))
						.andExpect(jsonPath("$.data[0].board").value(board));
			} else {
				result.andExpect(status().isForbidden());
				assertThat(api.snapshot()).isEqualTo(before);
			}
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("숨김 확정: 관리자만 되고, 일반 사용자는 403이며 아무것도 바뀌지 않는다")
		void adminHide(String board, Actor actor) throws Exception {
			Long postId = reportedPost(board);

			expectAdminOnly(actor, () -> api.adminProcess(tokens.get(actor), "hide", "POST", postId), () -> {
				assertThat(api.postRow(postId).get("HIDDEN_AT")).isNotNull();
				assertThat(statuses(postId)).containsExactly("ACCEPTED");
			});
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("기각: 관리자만 되고, 일반 사용자는 403이며 아무것도 바뀌지 않는다")
		void adminDismiss(String board, Actor actor) throws Exception {
			Long postId = reportedPost(board);

			expectAdminOnly(actor, () -> api.adminProcess(tokens.get(actor), "dismiss", "POST", postId), () ->
					assertThat(statuses(postId)).containsExactly("DISMISSED"));
		}

		@ParameterizedTest(name = "{0} 게시판 · {1}")
		@MethodSource("boardsAndActors")
		@DisplayName("되살리기: 관리자만 되고, 일반 사용자는 403이며 아무것도 바뀌지 않는다")
		void adminRestore(String board, Actor actor) throws Exception {
			Long postId = reportedPost(board);
			api.hidePost(postId);

			expectAdminOnly(actor, () -> api.adminProcess(tokens.get(actor), "restore", "POST", postId), () -> {
				assertThat(api.postRow(postId).get("HIDDEN_AT")).isNull();
				assertThat(statuses(postId)).containsExactly("DISMISSED");
			});
		}

		/** 커뮤니티 API와 달리 관리자 API는 Security가 토큰의 권한으로 먼저 거른다 (3.2). DB만 관리자인 사람은 다시 로그인하기 전까지 들어갈 수 없다 */
		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"list", "hide", "dismiss", "restore"})
		@DisplayName("토큰은 일반 사용자인데 DB에서 관리자가 된 사람은 관리자 API에서 403이고 아무것도 바뀌지 않는다 (3.2)")
		void promotedInDbOnly(String action) throws Exception {
			Long postId = reportedPost("FREE");
			if (action.equals("restore")) {
				api.hidePost(postId);
			}
			api.setAuthority(Actor.PATIENT.username, "ADMIN");
			String token = tokens.get(Actor.PATIENT);
			String before = api.snapshot();

			ResultActions result = action.equals("list")
					? api.adminReports(token, "PENDING")
					: api.adminProcess(token, action, "POST", postId);

			result.andExpect(status().isForbidden());
			assertThat(api.snapshot()).isEqualTo(before);
		}

		// ---- 도우미 ----

		/** 관리자 글쓴이가 쓴 글에 다른 관리자가 신고 1건을 넣는다 */
		private Long reportedPost(String board) throws Exception {
			Long postId = writersPost(board);
			api.report(reporter, "POST", postId).andExpect(status().isOk());
			return postId;
		}

		private void expectAdminOnly(Actor actor, Request request, Check whenAdmin) throws Exception {
			String before = api.snapshot();

			ResultActions result = request.run();

			if (actor == Actor.ADMIN) {
				result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
				whenAdmin.run();
			} else {
				result.andExpect(status().isForbidden());
				assertThat(api.snapshot()).isEqualTo(before);
			}
		}

		private void assertReportedBy(String type, Long targetId, Actor actor) {
			List<Map<String, Object>> rows = api.reportRows(type, targetId);
			assertThat(rows).hasSize(1);
			assertThat(((Number) rows.get(0).get("REPORTER_ID")).longValue()).isEqualTo(api.userId(actor.username));
		}

		private List<String> statuses(Long postId) {
			return api.reportRows("POST", postId).stream().map(r -> (String) r.get("STATUS")).toList();
		}
	}

	// ======================================================================
	// 2. 보통·숨김·삭제 × 작성자·다른 사람·관리자 (4장, D8)
	// ======================================================================
	// 표의 열: AUTHOR는 환자(대상 작성자), OTHER는 보호자, ADMIN은 관리자(작성자 아님). 게시판은 자유게시판.
	// 값: 200, 404(없는 id와 같은 응답), 400숨김(CM005), 400본인(CM007)
	//     목록에서는 보임, 숨김표시(작성자에게 hidden: true로 보임), 자리(content·author가 null인 자리만), 빠짐

	enum State { NORMAL, HIDDEN, DELETED }

	/** 4.1 글. 신고는 5.4. */
	private static final String TABLE_POST = """
			동작      상태     AUTHOR    OTHER  ADMIN
			상세      NORMAL   보임      보임   보임
			상세      HIDDEN   숨김표시  404    404
			상세      DELETED  404       404    404
			목록      NORMAL   보임      보임   보임
			목록      HIDDEN   숨김표시  빠짐   빠짐
			목록      DELETED  빠짐      빠짐   빠짐
			댓글목록  NORMAL   200       200    200
			댓글목록  HIDDEN   200       404    404
			댓글목록  DELETED  404       404    404
			댓글작성  NORMAL   200       200    200
			댓글작성  HIDDEN   400숨김   404    404
			댓글작성  DELETED  404       404    404
			수정      NORMAL   200       404    404
			수정      HIDDEN   400숨김   404    404
			수정      DELETED  404       404    404
			삭제      NORMAL   200       404    404
			삭제      HIDDEN   200       404    404
			삭제      DELETED  404       404    404
			신고      NORMAL   400본인   200    200
			신고      HIDDEN   400본인   404    404
			신고      DELETED  404       404    404
			""";

	/** 4.2 최상위 댓글(답글 없음). 댓글수는 글 목록의 commentCount (D6) */
	private static final String TABLE_COMMENT = """
			동작    상태     AUTHOR    OTHER  ADMIN
			목록    NORMAL   보임      보임   보임
			목록    HIDDEN   숨김표시  빠짐   빠짐
			목록    DELETED  빠짐      빠짐   빠짐
			수정    NORMAL   200       404    404
			수정    HIDDEN   400숨김   404    404
			수정    DELETED  404       404    404
			삭제    NORMAL   200       404    404
			삭제    HIDDEN   200       404    404
			삭제    DELETED  404       404    404
			답글    NORMAL   200       200    200
			답글    HIDDEN   400숨김   404    404
			답글    DELETED  404       404    404
			신고    NORMAL   400본인   200    200
			신고    HIDDEN   400본인   404    404
			신고    DELETED  404       404    404
			댓글수  NORMAL   1         1      1
			댓글수  HIDDEN   0         0      0
			댓글수  DELETED  0         0      0
			""";

	/** 4.2 보이는 답글(관리자 글쓴이가 단 것)이 하나 달린 최상위 댓글 */
	private static final String TABLE_COMMENT_WITH_REPLY = """
			동작  상태     AUTHOR    OTHER  ADMIN
			목록  NORMAL   보임      보임   보임
			목록  HIDDEN   숨김표시  자리   자리
			목록  DELETED  자리      자리   자리
			답글  NORMAL   200       200    200
			답글  HIDDEN   400숨김   404    404
			답글  DELETED  404       404    404
			""";

	/** 4.2 답글. 부모는 관리자 글쓴이가 단 보이는 최상위 댓글이다 */
	private static final String TABLE_REPLY = """
			동작    상태     AUTHOR    OTHER  ADMIN
			목록    NORMAL   보임      보임   보임
			목록    HIDDEN   숨김표시  빠짐   빠짐
			목록    DELETED  빠짐      빠짐   빠짐
			수정    NORMAL   200       404    404
			수정    HIDDEN   400숨김   404    404
			수정    DELETED  404       404    404
			삭제    NORMAL   200       404    404
			삭제    HIDDEN   200       404    404
			삭제    DELETED  404       404    404
			신고    NORMAL   400본인   200    200
			신고    HIDDEN   400본인   404    404
			신고    DELETED  404       404    404
			댓글수  NORMAL   2         2      2
			댓글수  HIDDEN   1         1      1
			댓글수  DELETED  1         1      1
			""";

	/**
	 * 4.1 "글이 404이면 그 글의 댓글 목록·댓글 작성·신고도 404다"와 6.3 (2026-12-16 결정).
	 * 글은 환자(AUTHOR)가 쓰고, 그 글에 보호자(OTHER)가 댓글을 단 뒤 글의 상태를 바꾼다. 표의 동작 대상은 보호자의 댓글이다.
	 * 열: AUTHOR는 글 작성자, OTHER는 댓글 작성자, ADMIN은 관리자.
	 */
	private static final String TABLE_COMMENT_OF_POST = """
			동작      글상태   AUTHOR    OTHER  ADMIN
			댓글목록  HIDDEN   보임      404    404
			댓글목록  DELETED  404       404    404
			답글      HIDDEN   400숨김   404    404
			답글      DELETED  404       404    404
			수정      HIDDEN   404       404    404
			수정      DELETED  404       404    404
			삭제      HIDDEN   404       404    404
			삭제      DELETED  404       404    404
			신고      HIDDEN   200       404    404
			신고      DELETED  404       404    404
			""";

	private static final List<Actor> STATE_COLUMNS = List.of(Actor.PATIENT, Actor.GUARDIAN, Actor.ADMIN);

	@Nested
	@DisplayName("글·댓글 상태 × 보는 사람 (4장, D8, 6.3)")
	class StateByViewer {

		static Stream<Arguments> postCases() {
			return cases(TABLE_POST);
		}

		static Stream<Arguments> commentCases() {
			return cases(TABLE_COMMENT);
		}

		static Stream<Arguments> commentWithReplyCases() {
			return cases(TABLE_COMMENT_WITH_REPLY);
		}

		static Stream<Arguments> replyCases() {
			return cases(TABLE_REPLY);
		}

		static Stream<Arguments> commentOfPostCases() {
			return cases(TABLE_COMMENT_OF_POST);
		}

		@ParameterizedTest(name = "{0} · {1} · {2} → {3}")
		@MethodSource("postCases")
		@DisplayName("글 (4.1)")
		void post(String action, State state, Actor viewer, String expected) throws Exception {
			String author = tokens.get(Actor.PATIENT);
			Long postId = api.idOf(api.createPost(author, "FREE"));
			switch (state) {
				case HIDDEN -> api.hidePost(postId);
				case DELETED -> api.deletePost(author, postId).andExpect(status().isOk());
				case NORMAL -> { }
			}
			String token = tokens.get(viewer);

			switch (action) {
				case "상세" -> {
					if (expected.equals("404")) {
						expectRequest("404", id -> api.postDetail(token, id), postId, false);
					} else {
						api.postDetail(token, postId).andExpect(status().isOk())
								.andExpect(jsonPath("$.data.id").value(postId))
								.andExpect(jsonPath("$.data.hidden").value(expected.equals("숨김표시")));
					}
				}
				case "목록" -> expectInPostList(token, postId, expected);
				case "댓글목록" -> expectRequest(expected, id -> api.comments(token, id), postId, false);
				case "댓글작성" -> expectRequest(expected, id -> api.createComment(token, id, null), postId, true);
				case "수정" -> expectRequest(expected, id -> api.updatePost(token, id), postId, true);
				case "삭제" -> expectRequest(expected, id -> api.deletePost(token, id), postId, true);
				case "신고" -> expectRequest(expected, id -> api.report(token, "POST", id), postId, true);
				default -> fail("표에 없는 동작: " + action);
			}
		}

		@ParameterizedTest(name = "{0} · {1} · {2} → {3}")
		@MethodSource("commentCases")
		@DisplayName("최상위 댓글 (4.2)")
		void comment(String action, State state, Actor viewer, String expected) throws Exception {
			Long postId = writersPost("FREE");
			Long commentId = api.idOf(api.createComment(tokens.get(Actor.PATIENT), postId, null));
			applyCommentState(commentId, state);

			commentAction(action, viewer, postId, commentId, expected,
					body -> JsonPath.read(body, "$.data[?(@.id == " + commentId + ")]"));
		}

		@ParameterizedTest(name = "{0} · {1} · {2} → {3}")
		@MethodSource("commentWithReplyCases")
		@DisplayName("보이는 답글이 달린 최상위 댓글 (4.2)")
		void commentWithReply(String action, State state, Actor viewer, String expected) throws Exception {
			Long postId = writersPost("FREE");
			Long commentId = api.idOf(api.createComment(tokens.get(Actor.PATIENT), postId, null));
			Long replyId = api.idOf(api.createComment(writer, postId, commentId));
			applyCommentState(commentId, state);
			String token = tokens.get(viewer);

			switch (action) {
				case "목록" -> {
					String body = body(api.comments(token, postId).andExpect(status().isOk()));
					List<Map<String, Object>> found = JsonPath.read(body, "$.data[?(@.id == " + commentId + ")]");
					assertThat(found).hasSize(1);
					Map<String, Object> row = found.get(0);
					assertThat(ids(body, "$.data[0].replies[*].id")).containsExactly(replyId);
					switch (expected) {
						case "보임", "숨김표시" -> {
							assertThat(row.get("content")).isEqualTo("댓글");
							assertThat(row.get("author")).isNotNull();
							assertThat(row.get("hidden")).isEqualTo(expected.equals("숨김표시"));
						}
						case "자리" -> {
							assertThat(row.get("content")).isNull();
							assertThat(row.get("author")).isNull();
							assertThat(row.get("mine")).isEqualTo(false);
							assertThat(row.get("deleted")).isEqualTo(state == State.DELETED);
							assertThat(row.get("hidden")).isEqualTo(state == State.HIDDEN);
						}
						default -> fail("표에 없는 값: " + expected);
					}
				}
				case "답글" -> expectRequest(expected, id -> api.createComment(token, postId, id), commentId, true);
				default -> fail("표에 없는 동작: " + action);
			}
		}

		@ParameterizedTest(name = "{0} · {1} · {2} → {3}")
		@MethodSource("replyCases")
		@DisplayName("답글 (4.2)")
		void reply(String action, State state, Actor viewer, String expected) throws Exception {
			Long postId = writersPost("FREE");
			Long parentId = writersComment(postId);
			Long replyId = api.idOf(api.createComment(tokens.get(Actor.PATIENT), postId, parentId));
			applyCommentState(replyId, state);

			commentAction(action, viewer, postId, replyId, expected,
					body -> JsonPath.read(body, "$.data[*].replies[?(@.id == " + replyId + ")]"));
		}

		@Test
		@DisplayName("자리만 남은 댓글은 답글이 모두 사라지면 자리도 사라진다 (4.2)")
		void placeholderDisappears() throws Exception {
			Long postId = writersPost("FREE");
			Long commentId = api.idOf(api.createComment(tokens.get(Actor.PATIENT), postId, null));
			Long replyId = api.idOf(api.createComment(writer, postId, commentId));
			api.deleteComment(tokens.get(Actor.PATIENT), commentId).andExpect(status().isOk());

			api.deleteComment(writer, replyId).andExpect(status().isOk());

			for (Actor viewer : STATE_COLUMNS) {
				api.comments(tokens.get(viewer), postId).andExpect(status().isOk())
						.andExpect(jsonPath("$.data").isEmpty());
			}
		}

		@ParameterizedTest(name = "{0} · 글 {1} · {2} → {3}")
		@MethodSource("commentOfPostCases")
		@DisplayName("숨김·삭제된 글의 남의 댓글 (4.1, 6.3)")
		void commentOfPost(String action, State postState, Actor viewer, String expected) throws Exception {
			String postAuthor = tokens.get(Actor.PATIENT);
			Long postId = api.idOf(api.createPost(postAuthor, "FREE"));
			Long commentId = api.idOf(api.createComment(tokens.get(Actor.GUARDIAN), postId, null));
			switch (postState) {
				case HIDDEN -> api.hidePost(postId);
				case DELETED -> api.deletePost(postAuthor, postId).andExpect(status().isOk());
				case NORMAL -> fail("이 표는 숨김·삭제만 본다");
			}
			String token = tokens.get(viewer);

			switch (action) {
				case "댓글목록" -> {
					if (expected.equals("보임")) {
						String body = body(api.comments(token, postId).andExpect(status().isOk()));
						assertThat(ids(body, "$.data[*].id")).containsExactly(commentId);
					} else {
						expectRequest(expected, id -> api.comments(token, id), postId, false);
					}
				}
				case "답글" -> expectRequest(expected, id -> api.createComment(token, postId, id), commentId, true);
				case "수정" -> expectRequest(expected, id -> api.updateComment(token, id), commentId, true);
				case "삭제" -> expectRequest(expected, id -> api.deleteComment(token, id), commentId, true);
				case "신고" -> expectRequest(expected, id -> api.report(token, "COMMENT", id), commentId, true);
				default -> fail("표에 없는 동작: " + action);
			}
		}

		// ---- 도우미 ----

		/** 최상위 댓글 표와 답글 표의 공통 동작. finder는 댓글 목록 본문에서 대상 댓글을 찾는다 */
		private void commentAction(String action, Actor viewer, Long postId, Long commentId, String expected,
				Finder finder) throws Exception {
			String token = tokens.get(viewer);
			switch (action) {
				case "목록" -> {
					String body = body(api.comments(token, postId).andExpect(status().isOk()));
					List<Map<String, Object>> found = finder.find(body);
					switch (expected) {
						case "보임", "숨김표시" -> {
							assertThat(found).hasSize(1);
							assertThat(found.get(0).get("content")).isEqualTo("댓글");
							assertThat(found.get(0).get("hidden")).isEqualTo(expected.equals("숨김표시"));
						}
						case "빠짐" -> assertThat(found).isEmpty();
						default -> fail("표에 없는 값: " + expected);
					}
				}
				case "수정" -> expectRequest(expected, id -> api.updateComment(token, id), commentId, true);
				case "삭제" -> expectRequest(expected, id -> api.deleteComment(token, id), commentId, true);
				case "답글" -> expectRequest(expected, id -> api.createComment(token, postId, id), commentId, true);
				case "신고" -> expectRequest(expected, id -> api.report(token, "COMMENT", id), commentId, true);
				case "댓글수" -> {
					String body = body(api.posts(token, "FREE").andExpect(status().isOk()));
					List<Number> counts = JsonPath.read(body, "$.data.posts[?(@.id == " + postId + ")].commentCount");
					assertThat(counts).hasSize(1);
					assertThat(counts.get(0).longValue()).isEqualTo(Long.parseLong(expected));
				}
				default -> fail("표에 없는 동작: " + action);
			}
		}

		/** 숨김은 DB로, 삭제는 작성자(환자)가 API로 한다 */
		private void applyCommentState(Long commentId, State state) throws Exception {
			switch (state) {
				case HIDDEN -> api.hideComment(commentId);
				case DELETED -> api.deleteComment(tokens.get(Actor.PATIENT), commentId).andExpect(status().isOk());
				case NORMAL -> { }
			}
		}

		/** 자유게시판 글 목록에서 그 글이 보이는지. 글은 하나뿐이라 totalCount도 함께 본다 (6.4) */
		private void expectInPostList(String token, Long postId, String expected) throws Exception {
			String body = body(api.posts(token, "FREE").andExpect(status().isOk()));
			List<Boolean> hidden = JsonPath.read(body, "$.data.posts[?(@.id == " + postId + ")].hidden");
			Number totalCount = JsonPath.read(body, "$.data.totalCount");
			switch (expected) {
				case "보임", "숨김표시" -> {
					assertThat(hidden).containsExactly(expected.equals("숨김표시"));
					assertThat(totalCount.longValue()).isEqualTo(1);
				}
				case "빠짐" -> {
					assertThat(hidden).isEmpty();
					assertThat(totalCount.longValue()).isZero();
				}
				default -> fail("표에 없는 값: " + expected);
			}
		}
	}

	// ======================================================================
	// 3. 환자 게시판의 글·댓글 id를 다른 경로에 넣기 (3.1, 6.3)
	// ======================================================================

	/** 환자 게시판 글 P, 그 글에 환자가 단 댓글 C, 보는 사람이 예전에 단 자기 댓글 V, 보는 사람이 읽을 수 있는 자유게시판 글 F */
	record PatientBoard(Long post, Long comment, Long ownComment, Long freePost) {
	}

	enum Path {
		POST_DETAIL("GET /posts/{P}"),
		COMMENT_LIST("GET /posts/{P}/comments"),
		COMMENT_CREATE("POST /posts/{P}/comments"),
		REPLY_CREATE("POST /posts/{P}/comments, parentId C"),
		REPLY_ON_FREE_POST("POST /posts/{F}/comments, parentId C"),
		POST_UPDATE("PUT /posts/{P}"),
		POST_DELETE("DELETE /posts/{P}"),
		COMMENT_UPDATE("PUT /comments/{C}"),
		COMMENT_DELETE("DELETE /comments/{C}"),
		OWN_COMMENT_UPDATE("PUT /comments/{V}"),
		OWN_COMMENT_DELETE("DELETE /comments/{V}"),
		REPORT_POST("POST /reports POST P"),
		REPORT_COMMENT("POST /reports COMMENT C"),
		REPORT_OWN_COMMENT("POST /reports COMMENT V");

		final String label;

		Path(String label) {
			this.label = label;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	@Nested
	@DisplayName("환자 게시판의 id를 다른 경로에 넣어도 보호자·기타에게 404 (3.1, 6.3)")
	class PatientBoardIdElsewhere {

		static Stream<Arguments> viewersAndPaths() {
			return Stream.of(Actor.GUARDIAN, Actor.OTHER)
					.flatMap(viewer -> Arrays.stream(Path.values()).map(path -> Arguments.of(viewer, path)));
		}

		@ParameterizedTest(name = "{0} · {1}")
		@MethodSource("viewersAndPaths")
		@DisplayName("없는 id와 같은 404이고 아무것도 바뀌지 않는다")
		void notFound(Actor viewer, Path path) throws Exception {
			PatientBoard p = patientBoard(viewer);
			String token = tokens.get(viewer);

			switch (path) {
				case POST_DETAIL -> expectNotFoundLikeMissing(id -> api.postDetail(token, id), p.post());
				case COMMENT_LIST -> expectNotFoundLikeMissing(id -> api.comments(token, id), p.post());
				case COMMENT_CREATE -> expectNotFoundLikeMissing(id -> api.createComment(token, id, null), p.post());
				case REPLY_CREATE -> expectNotFoundLikeMissing(id -> api.createComment(token, id, p.comment()), p.post());
				case REPLY_ON_FREE_POST -> expectNotFoundLikeMissing(id -> api.createComment(token, p.freePost(), id), p.comment());
				case POST_UPDATE -> expectNotFoundLikeMissing(id -> api.updatePost(token, id), p.post());
				case POST_DELETE -> expectNotFoundLikeMissing(id -> api.deletePost(token, id), p.post());
				case COMMENT_UPDATE -> expectNotFoundLikeMissing(id -> api.updateComment(token, id), p.comment());
				case COMMENT_DELETE -> expectNotFoundLikeMissing(id -> api.deleteComment(token, id), p.comment());
				case OWN_COMMENT_UPDATE -> expectNotFoundLikeMissing(id -> api.updateComment(token, id), p.ownComment());
				case OWN_COMMENT_DELETE -> expectNotFoundLikeMissing(id -> api.deleteComment(token, id), p.ownComment());
				case REPORT_POST -> expectNotFoundLikeMissing(id -> api.report(token, "POST", id), p.post());
				case REPORT_COMMENT -> expectNotFoundLikeMissing(id -> api.report(token, "COMMENT", id), p.comment());
				case REPORT_OWN_COMMENT -> expectNotFoundLikeMissing(id -> api.report(token, "COMMENT", id), p.ownComment());
			}
		}

		private PatientBoard patientBoard(Actor viewer) throws Exception {
			String patient = tokens.get(Actor.PATIENT);
			Long post = api.idOf(api.createPost(patient, "PATIENT"));
			Long comment = api.idOf(api.createComment(patient, post, null));
			Long ownComment = ownComment(viewer, post);
			Long freePost = writersPost("FREE");
			return new PatientBoard(post, comment, ownComment, freePost);
		}
	}

	// ======================================================================
	// 공통 도우미
	// ======================================================================

	@FunctionalInterface
	interface IdCall {
		ResultActions run(Long id) throws Exception;
	}

	@FunctionalInterface
	interface Request {
		ResultActions run() throws Exception;
	}

	@FunctionalInterface
	interface Check {
		void run() throws Exception;
	}

	@FunctionalInterface
	interface Finder {
		List<Map<String, Object>> find(String body);
	}

	static boolean canRead(String board, Actor actor) {
		return PERMISSION.get(board + "읽기" + actor);
	}

	static boolean canWrite(String board, Actor actor) {
		return PERMISSION.get(board + "글쓰기" + actor);
	}

	/** 표를 줄별 칸 목록으로 바꾼다. 첫 줄(머리글)은 뺀다 */
	static List<List<String>> rows(String table) {
		return table.lines().skip(1).map(String::strip).filter(line -> !line.isEmpty())
				.map(line -> List.of(line.split("\\s+"))).toList();
	}

	/** 상태 표를 (동작, 상태, 보는 사람, 기대값) 인자로 바꾼다 */
	static Stream<Arguments> cases(String table) {
		List<Arguments> result = new ArrayList<>();
		for (List<String> row : rows(table)) {
			for (int i = 0; i < STATE_COLUMNS.size(); i++) {
				result.add(Arguments.of(row.get(0), State.valueOf(row.get(1)), STATE_COLUMNS.get(i), row.get(2 + i)));
			}
		}
		return result.stream();
	}

	/**
	 * 표의 요청 결과 값(200, 404, 400숨김, 400본인)을 확인한다.
	 * 200이면 성공 응답이고, 쓰는 요청(mutates)이면 DB가 바뀌었는지 본다. 그 밖에는 DB가 그대로인지 본다.
	 */
	private void expectRequest(String expected, IdCall call, Long id, boolean mutates) throws Exception {
		switch (expected) {
			case "200" -> {
				String before = api.snapshot();
				call.run(id).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
				if (mutates) {
					assertThat(api.snapshot()).isNotEqualTo(before);
				}
			}
			case "404" -> expectNotFoundLikeMissing(call, id);
			case "400숨김" -> expectRejected(call, id, MSG_HIDDEN);
			case "400본인" -> expectRejected(call, id, MSG_SELF);
			default -> fail("표에 없는 값: " + expected);
		}
	}

	private void expectRejected(IdCall call, Long id, String message) throws Exception {
		String before = api.snapshot();
		expectError(call.run(id), 400, message);
		assertThat(api.snapshot()).isEqualTo(before);
	}

	/** 거부된 요청이 없는 id로 보낸 같은 요청과 상태·본문까지 같고, 둘 다 DB를 바꾸지 않았는지 (Q4) */
	private void expectNotFoundLikeMissing(IdCall call, Long id) throws Exception {
		String before = api.snapshot();

		ResultActions denied = call.run(id).andExpect(status().isNotFound()).andExpect(jsonPath("$.success").value(false));
		ResultActions missing = call.run(MISSING_ID).andExpect(status().isNotFound());

		assertThat(body(denied)).isEqualTo(body(missing));
		assertThat(api.snapshot()).isEqualTo(before);
	}

	private void expectError(ResultActions result, int status, String message) throws Exception {
		result.andExpect(status().is(status))
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.data").isEmpty())
				.andExpect(jsonPath("$.message").value(message));
	}

	/** 관리자 글쓴이가 그 게시판에 쓴 글 */
	private Long writersPost(String board) throws Exception {
		return api.idOf(api.createPost(writer, board));
	}

	/** 관리자 글쓴이가 그 글에 단 최상위 댓글 */
	private Long writersComment(Long postId) throws Exception {
		return api.idOf(api.createComment(writer, postId, null));
	}

	/** 사용자가 그 게시판에 쓴 자기 글. 지금 쓸 수 없는 게시판이면 잠시 관리자로 바꿔 쓰고 되돌린다 */
	private Long ownPost(Actor actor, String board) throws Exception {
		return asAdmin(actor, () -> api.idOf(api.createPost(tokens.get(actor), board)));
	}

	/** 사용자가 그 글에 단 자기 댓글. 지금 읽을 수 없는 게시판이면 잠시 관리자로 바꿔 달고 되돌린다 */
	private Long ownComment(Actor actor, Long postId) throws Exception {
		return asAdmin(actor, () -> api.idOf(api.createComment(tokens.get(actor), postId, null)));
	}

	/** 커뮤니티 API는 토큰이 아니라 DB의 권한을 보므로 (D2), DB만 바꾸면 같은 토큰으로 관리자처럼 쓸 수 있다 */
	private Long asAdmin(Actor actor, IdSupplier supplier) throws Exception {
		api.setAuthority(actor.username, "ADMIN");
		try {
			return supplier.get();
		} finally {
			api.setAuthority(actor.username, actor.authority);
		}
	}

	@FunctionalInterface
	interface IdSupplier {
		Long get() throws Exception;
	}

	private static List<Long> ids(String body, String path) {
		List<Number> ids = JsonPath.read(body, path);
		return ids.stream().map(Number::longValue).toList();
	}
}
