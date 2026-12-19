package com.gutlog.domain.community.controller;

import com.gutlog.domain.community.support.CommunityTestApi;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static com.gutlog.domain.community.support.CommunityTestApi.expectError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 신고 접수와 대기 신고 3건 자동 숨김 API 통합 테스트 (C07, design.md 3.1, 3.2, 4.1, 4.2, 5.4, 6.1~6.3, D10, D11, Q16, Q17).
 * 회원가입·로그인·글쓰기·댓글은 실제 API로 하고, 관리자는 회원가입으로 만들 수 없어 DB에서 권한을 바꾼다.
 * 관리자 처리 API는 C08에서 만들므로, 처리된 신고와 숨긴·지운 대상은 DB에서 직접 만든다.
 * 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CommunityReportControllerTest {

	private static final String REPORTS = "/api/community/reports";
	private static final String POSTS = "/api/community/posts";
	private static final String MSG_POST_NOT_FOUND = "게시글을 찾을 수 없습니다.";
	private static final String MSG_COMMENT_NOT_FOUND = "댓글을 찾을 수 없습니다.";
	private static final String MSG_DUPLICATE = "이미 신고했습니다.";
	private static final String MSG_SELF = "내 글이나 댓글은 신고할 수 없습니다.";
	private static final String MSG_DETAIL_REQUIRED = "신고 사유를 입력해 주세요.";
	private static final Timestamp SOME_TIME = Timestamp.valueOf(LocalDateTime.of(2026, 12, 16, 9, 0));

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;
	@Autowired TransactionTemplate tx;

	/** 환자 3명, 보호자, 기타, 관리자(역할은 환자). 글·댓글은 주로 patient1이 쓴다 */
	String patient1;
	String patient2;
	String patient3;
	String guardian1;
	String other1;
	String admin1;

	CommunityTestApi api;

	@BeforeEach
	void setUp() throws Exception {
		api = new CommunityTestApi(mockMvc, jdbc);
		patient1 = api.signupAndLogin("patient1", "PATIENT");
		patient2 = api.signupAndLogin("patient2", "PATIENT");
		patient3 = api.signupAndLogin("patient3", "PATIENT");
		guardian1 = api.signupAndLogin("guard1", "GUARDIAN");
		other1 = api.signupAndLogin("other1", "OTHER");
		admin1 = api.signupAdminAndLogin("admin1");
	}

	@AfterEach
	void cleanUp() {
		api.deleteCommunityRowsAndUsers();
	}

	@Nested
	@DisplayName("신고 접수 (5.4, Q16)")
	class Accept {

		@ParameterizedTest(name = "글 {0}")
		@ValueSource(strings = {"ABUSE", "SPAM", "MISINFORMATION", "PRIVACY"})
		@DisplayName("글을 각 사유로 신고하면 200이고 처리 대기 신고가 한 줄 생긴다")
		void reportPost(String reason) throws Exception {
			Long postId = api.postId(patient1, "FREE");

			api.report(patient2, "POST", postId, reason)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andExpect(jsonPath("$.data").value(nullValue()));

			List<Map<String, Object>> rows = api.reportRows("POST", postId);
			assertThat(rows).hasSize(1);
			Map<String, Object> row = rows.get(0);
			assertThat(row.get("REPORTER_ID")).isEqualTo(api.userId("patient2"));
			assertThat(row.get("REASON")).isEqualTo(reason);
			assertThat(row.get("DETAIL")).isNull();
			assertThat(row.get("STATUS")).isEqualTo("PENDING");
			assertThat(row.get("HANDLED_BY")).isNull();
			assertThat(row.get("HANDLED_AT")).isNull();
			assertThat(row.get("CREATED_AT")).isNotNull();
		}

		@ParameterizedTest(name = "댓글 {0}")
		@ValueSource(strings = {"ABUSE", "SPAM", "MISINFORMATION", "PRIVACY"})
		@DisplayName("댓글을 각 사유로 신고하면 200이고 처리 대기 신고가 한 줄 생긴다")
		void reportComment(String reason) throws Exception {
			Long postId = api.postId(patient2, "FREE");
			Long commentId = api.commentId(patient1, postId);

			api.report(patient2, "COMMENT", commentId, reason).andExpect(status().isOk());

			List<Map<String, Object>> rows = api.reportRows("COMMENT", commentId);
			assertThat(rows).hasSize(1);
			assertThat(rows.get(0).get("REPORTER_ID")).isEqualTo(api.userId("patient2"));
			assertThat(rows.get(0).get("REASON")).isEqualTo(reason);
			assertThat(rows.get(0).get("STATUS")).isEqualTo("PENDING");
			assertThat(api.reportRows("POST", postId)).isEmpty();
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("기타(OTHER) 사유는 detail과 함께 신고되고 detail이 저장된다")
		void other(String type) throws Exception {
			Long id = target(type);

			api.report(patient2, type, id, "OTHER", "내용이 이상해요").andExpect(status().isOk());

			Map<String, Object> row = api.reportRows(type, id).get(0);
			assertThat(row.get("REASON")).isEqualTo("OTHER");
			assertThat(row.get("DETAIL")).isEqualTo("내용이 이상해요");
		}

		@Test
		@DisplayName("답글도 신고할 수 있다")
		void reply() throws Exception {
			Long postId = api.postId(patient2, "FREE");
			Long parentId = api.commentId(patient2, postId);
			Long replyId = api.replyId(patient1, postId, parentId);

			api.report(patient2, "COMMENT", replyId, "SPAM").andExpect(status().isOk());

			assertThat(api.reportRows("COMMENT", replyId)).hasSize(1);
		}

		@Test
		@DisplayName("숨긴 내 글에 남이 단 댓글은 글 작성자가 신고할 수 있다 (글 작성자에게는 글이 보인다)")
		void commentOnOwnHiddenPost() throws Exception {
			Long postId = api.postId(patient2, "FREE");
			Long commentId = api.commentId(patient1, postId);
			api.hidePost(postId);

			api.report(patient2, "COMMENT", commentId, "SPAM").andExpect(status().isOk());
		}

		@Test
		@DisplayName("신고가 1~2건이면 대상은 숨겨지지 않는다")
		void notHiddenYet() throws Exception {
			Long postId = api.postId(patient1, "FREE");

			api.report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			assertThat(api.postRow(postId).get("HIDDEN_AT")).isNull();

			api.report(guardian1, "POST", postId, "SPAM").andExpect(status().isOk());
			assertThat(api.postRow(postId).get("HIDDEN_AT")).isNull();
			api.postDetail(other1, postId).andExpect(status().isOk());
		}

		@Test
		@DisplayName("로그인하지 않으면 401이다")
		void unauthenticated() throws Exception {
			Long postId = api.postId(patient1, "FREE");

			mockMvc.perform(post(REPORTS).contentType(MediaType.APPLICATION_JSON).content("""
							{"targetType": "POST", "targetId": %d, "reason": "SPAM"}
							""".formatted(postId)))
					.andExpect(status().isUnauthorized());
			assertThat(api.reportRows("POST", postId)).isEmpty();
		}
	}

	@Nested
	@DisplayName("기타 사유의 detail (5.4, D11)")
	class Detail {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("기타 사유인데 detail이 없으면 400 사유 입력이고 저장되지 않는다")
		void missing(String type) throws Exception {
			Long id = target(type);

			expectDetailRequired(api.reportJson(patient2, """
					{"targetType": "%s", "targetId": %d, "reason": "OTHER"}
					""".formatted(type, id)));
			expectDetailRequired(api.reportJson(patient2, """
					{"targetType": "%s", "targetId": %d, "reason": "OTHER", "detail": null}
					""".formatted(type, id)));
			assertThat(api.reportRows(type, id)).isEmpty();
		}

		@ParameterizedTest(name = "[{index}] \"{0}\"")
		@ValueSource(strings = {"", " ", "\\t\\n", "\\u00A0", "\\u200B", "\\u3164", "\\uFEFF \\u2800"})
		@DisplayName("기타 사유의 detail이 공백·보이지 않는 문자뿐이면 400 사유 입력이다")
		void blank(String value) throws Exception {
			Long postId = api.postId(patient1, "FREE");

			expectDetailRequired(api.report(patient2, "POST", postId, "OTHER", value));
			assertThat(api.reportRows("POST", postId)).isEmpty();
		}

		@Test
		@DisplayName("볼 수 없는 대상이어도 기타 사유의 detail이 없으면 먼저 400이다")
		void checkedBeforeTarget() throws Exception {
			expectDetailRequired(api.report(patient2, "POST", 999_999L, "OTHER", " "));
		}

		@Test
		@DisplayName("앞뒤 공백을 지운 뒤 저장하고, 가운데 공백과 줄바꿈은 그대로 둔다")
		void stripped() throws Exception {
			Long postId = api.postId(patient1, "FREE");

			api.report(patient2, "POST", postId, "OTHER", "  \\u200B첫 줄\\n둘째  줄\\t ").andExpect(status().isOk());

			assertThat(api.reportRows("POST", postId).get(0).get("DETAIL")).isEqualTo("첫 줄\n둘째  줄");
		}

		@Test
		@DisplayName("앞뒤 공백을 지운 뒤 200자까지 받는다")
		void maxLength() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			String detail = "가".repeat(200);

			api.report(patient2, "POST", postId, "OTHER", "  " + detail + "  ").andExpect(status().isOk());

			assertThat(api.reportRows("POST", postId).get(0).get("DETAIL")).isEqualTo(detail);
		}

		@Test
		@DisplayName("기타 사유의 detail이 201자면 400이고 저장되지 않는다")
		void tooLong() throws Exception {
			Long postId = api.postId(patient1, "FREE");

			api.report(patient2, "POST", postId, "OTHER", "가".repeat(201))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.message").value("신고 사유는 200자 이하로 입력해주세요."));
			assertThat(api.reportRows("POST", postId)).isEmpty();
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"ABUSE", "SPAM", "MISINFORMATION", "PRIVACY"})
		@DisplayName("기타가 아닌 사유에 detail을 보내면 길이와 관계없이 접수되고 detail은 저장하지 않는다 (D11)")
		void ignoredForOtherReasons(String reason) throws Exception {
			Long postId = api.postId(patient1, "FREE");
			Long commentId = api.commentId(patient1, postId);

			api.report(patient2, "POST", postId, reason, "짧은 설명").andExpect(status().isOk());
			api.report(patient2, "COMMENT", commentId, reason, "가".repeat(300)).andExpect(status().isOk());

			assertThat(api.reportRows("POST", postId).get(0).get("DETAIL")).isNull();
			assertThat(api.reportRows("COMMENT", commentId).get(0).get("DETAIL")).isNull();
		}
	}

	@Nested
	@DisplayName("입력 검증")
	class Validation {

		@ParameterizedTest(name = "[{index}] {0}")
		@ValueSource(strings = {
				"{\"targetId\": %d, \"reason\": \"SPAM\"}",
				"{\"targetType\": \"POST\", \"reason\": \"SPAM\"}",
				"{\"targetType\": \"POST\", \"targetId\": %d}",
				"{\"targetType\": null, \"targetId\": %d, \"reason\": \"SPAM\"}",
				"{\"targetType\": \"POST\", \"targetId\": null, \"reason\": \"SPAM\"}",
				"{\"targetType\": \"POST\", \"targetId\": %d, \"reason\": null}",
				"{}"
		})
		@DisplayName("대상 종류·대상 id·사유가 빠지면 400이다")
		void missing(String json) throws Exception {
			Long postId = api.postId(patient1, "FREE");

			api.reportJson(patient2, json.formatted(postId))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false));
			assertThat(api.reportRows("POST", postId)).isEmpty();
		}

		@ParameterizedTest(name = "[{index}] {0}")
		@ValueSource(strings = {
				"{\"targetType\": \"USER\", \"targetId\": %d, \"reason\": \"SPAM\"}",
				"{\"targetType\": \"post\", \"targetId\": %d, \"reason\": \"SPAM\"}",
				"{\"targetType\": \"POST\", \"targetId\": %d, \"reason\": \"BORING\"}",
				"{\"targetType\": \"POST\", \"targetId\": \"abc\", \"reason\": \"SPAM\"}"
		})
		@DisplayName("enum에 없는 값이나 숫자가 아닌 id는 400이다")
		void invalid(String json) throws Exception {
			Long postId = api.postId(patient1, "FREE");

			api.reportJson(patient2, json.formatted(postId))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false));
			assertThat(api.reportRows("POST", postId)).isEmpty();
		}
	}

	@Nested
	@DisplayName("중복 신고 (Q17, 6.2)")
	class Duplicate {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("같은 대상을 다시 신고하면 사유가 달라도 409 이미 신고함이고 신고는 1건이다")
		void again(String type) throws Exception {
			Long id = target(type);
			api.report(patient2, type, id, "SPAM").andExpect(status().isOk());

			expectDuplicate(api.report(patient2, type, id, "SPAM"));
			expectDuplicate(api.report(patient2, type, id, "OTHER", "다른 사유"));

			assertThat(api.reportRows(type, id)).hasSize(1);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"ACCEPTED", "DISMISSED"})
		@DisplayName("내 신고가 처리된 뒤에도 같은 대상은 다시 신고할 수 없다")
		void afterHandled(String status) throws Exception {
			Long postId = api.postId(patient1, "FREE");
			api.report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			jdbc.update("update community_report set status = ?", status);

			expectDuplicate(api.report(patient2, "POST", postId, "SPAM"));
			assertThat(api.reportRows("POST", postId)).hasSize(1);
		}

		@Test
		@DisplayName("다른 사람은 같은 대상을 신고할 수 있고, 같은 사람도 다른 대상은 신고할 수 있다")
		void othersAndOtherTargets() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			Long otherPostId = api.postId(patient1, "FREE");
			Long commentId = api.commentId(patient1, postId);
			api.report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());

			api.report(guardian1, "POST", postId, "SPAM").andExpect(status().isOk());
			api.report(patient2, "POST", otherPostId, "SPAM").andExpect(status().isOk());
			api.report(patient2, "COMMENT", commentId, "SPAM").andExpect(status().isOk());

			assertThat(api.reportRows("POST", postId)).hasSize(2);
			assertThat(api.reportRows("POST", otherPostId)).hasSize(1);
			assertThat(api.reportRows("COMMENT", commentId)).hasSize(1);
		}
	}

	@Nested
	@DisplayName("자기 신고 (3.2, Q17)")
	class Self {

		@Test
		@DisplayName("내 글·댓글·답글을 신고하면 400이고 저장되지 않는다")
		void own() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			Long commentId = api.commentId(patient1, postId);
			Long replyId = api.replyId(patient1, postId, commentId);

			expectSelf(api.report(patient1, "POST", postId, "SPAM"));
			expectSelf(api.report(patient1, "COMMENT", commentId, "SPAM"));
			expectSelf(api.report(patient1, "COMMENT", replyId, "OTHER", "내 답글"));

			assertThat(api.reportRows("POST", postId)).isEmpty();
			assertThat(api.reportRows("COMMENT", commentId)).isEmpty();
			assertThat(api.reportRows("COMMENT", replyId)).isEmpty();
		}

		@Test
		@DisplayName("숨겨진 내 글·댓글은 나에게 보이므로 404가 아니라 400 자기 신고다")
		void ownHidden() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			Long commentId = api.commentId(patient1, postId);
			api.hideComment(commentId);
			api.hidePost(postId);

			expectSelf(api.report(patient1, "POST", postId, "SPAM"));
			expectSelf(api.report(patient1, "COMMENT", commentId, "SPAM"));
		}

		@Test
		@DisplayName("관리자도 자기 글은 신고할 수 없다")
		void admin() throws Exception {
			Long postId = api.postId(admin1, "INFO");

			expectSelf(api.report(admin1, "POST", postId, "SPAM"));
		}
	}

	@Nested
	@DisplayName("볼 수 없는 대상 (4.1, 4.2, 6.3)")
	class NotFound {

		@Test
		@DisplayName("없는 글·댓글 id는 404다")
		void notExists() throws Exception {
			expectPostNotFound(api.report(patient2, "POST", 999_999L, "SPAM"));
			expectCommentNotFound(api.report(patient2, "COMMENT", 999_999L, "SPAM"));
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient1", "patient2", "admin1"})
		@DisplayName("삭제한 글은 작성자를 포함해 모두에게 404다")
		void deletedPost(String who) throws Exception {
			Long postId = api.postId(patient1, "FREE");
			api.markPostDeleted(postId);

			expectPostNotFound(api.report(token(who), "POST", postId, "SPAM"));
			assertThat(api.reportRows("POST", postId)).isEmpty();
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient2", "guard1", "admin1"})
		@DisplayName("남의 숨긴 글은 관리자를 포함해 404다")
		void othersHiddenPost(String who) throws Exception {
			Long postId = api.postId(patient1, "FREE");
			api.hidePost(postId);

			expectPostNotFound(api.report(token(who), "POST", postId, "SPAM"));
			assertThat(api.reportRows("POST", postId)).isEmpty();
		}

		@ParameterizedTest(name = "{0} 게시판 / {1}")
		@CsvSource({"PATIENT, guard1", "PATIENT, other1", "GUARDIAN, patient2", "GUARDIAN, other1"})
		@DisplayName("읽을 수 없는 게시판의 글과 그 글의 댓글은 404다")
		void unreadableBoard(String board, String who) throws Exception {
			String author = board.equals("PATIENT") ? patient1 : guardian1;
			Long postId = api.postId(author, board);
			Long commentId = api.commentId(author, postId);

			expectPostNotFound(api.report(token(who), "POST", postId, "SPAM"));
			expectCommentNotFound(api.report(token(who), "COMMENT", commentId, "SPAM"));
			assertThat(api.reportRows("POST", postId)).isEmpty();
			assertThat(api.reportRows("COMMENT", commentId)).isEmpty();
		}

		@ParameterizedTest(name = "{0} 게시판 / {1}")
		@CsvSource({"PATIENT, patient2", "PATIENT, admin1", "GUARDIAN, admin1", "INFO, patient2", "INFO, guard1",
				"INFO, other1", "QUESTION, other1"})
		@DisplayName("읽을 수 있는 게시판(정보 게시판 포함)의 글과 댓글은 신고할 수 있다 (3.1, Q15)")
		void readableBoard(String board, String who) throws Exception {
			String author = switch (board) {
				case "GUARDIAN" -> guardian1;
				case "INFO" -> admin1;
				default -> patient1;
			};
			Long postId = api.postId(author, board);
			Long commentId = api.commentId(author, postId);

			api.report(token(who), "POST", postId, "SPAM").andExpect(status().isOk());
			api.report(token(who), "COMMENT", commentId, "SPAM").andExpect(status().isOk());
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient2", "admin1"})
		@DisplayName("지운 댓글과 남의 숨긴 댓글은 관리자를 포함해 404다")
		void deletedOrHiddenComment(String who) throws Exception {
			Long postId = api.postId(patient3, "FREE");
			Long deletedId = api.commentId(patient1, postId);
			Long hiddenId = api.commentId(patient1, postId);
			api.markCommentDeleted(deletedId);
			api.hideComment(hiddenId);

			expectCommentNotFound(api.report(token(who), "COMMENT", deletedId, "SPAM"));
			expectCommentNotFound(api.report(token(who), "COMMENT", hiddenId, "SPAM"));
			assertThat(api.reportRows("COMMENT", deletedId)).isEmpty();
			assertThat(api.reportRows("COMMENT", hiddenId)).isEmpty();
		}

		@Test
		@DisplayName("답글이 있어 자리만 남은 댓글(지움·숨김)은 404다 (4.2)")
		void placeholder() throws Exception {
			Long postId = api.postId(patient3, "FREE");
			Long deletedId = api.commentId(patient1, postId);
			Long hiddenId = api.commentId(patient1, postId);
			api.replyId(patient3, postId, deletedId);
			api.replyId(patient3, postId, hiddenId);
			api.markCommentDeleted(deletedId);
			api.hideComment(hiddenId);

			expectCommentNotFound(api.report(patient2, "COMMENT", deletedId, "SPAM"));
			expectCommentNotFound(api.report(patient2, "COMMENT", hiddenId, "SPAM"));
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient2", "admin1"})
		@DisplayName("남의 숨긴 글이나 지운 글에 달린 댓글은 보이는 댓글이어도 404다 (6.3)")
		void commentOnInvisiblePost(String who) throws Exception {
			Long hiddenPostId = api.postId(patient1, "FREE");
			Long deletedPostId = api.postId(patient1, "FREE");
			Long onHidden = api.commentId(patient3, hiddenPostId);
			Long onDeleted = api.commentId(patient3, deletedPostId);
			api.hidePost(hiddenPostId);
			api.markPostDeleted(deletedPostId);

			expectCommentNotFound(api.report(token(who), "COMMENT", onHidden, "SPAM"));
			expectCommentNotFound(api.report(token(who), "COMMENT", onDeleted, "SPAM"));
			assertThat(api.reportRows("COMMENT", onHidden)).isEmpty();
			assertThat(api.reportRows("COMMENT", onDeleted)).isEmpty();
		}

		@Test
		@DisplayName("볼 수 없는 대상은 이미 신고했어도 409가 아니라 404다")
		void notFoundBeforeDuplicate() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			api.report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			api.hidePost(postId);

			expectPostNotFound(api.report(patient2, "POST", postId, "SPAM"));
		}

		@Test
		@DisplayName("관리자였다가 권한이 풀리면 역할 밖 게시판(보호자 게시판)의 글은 바로 404다 (D2)")
		void demotedAdmin() throws Exception {
			Long postId = api.postId(guardian1, "GUARDIAN");
			jdbc.update("update users set authority = 'USER' where username = ?", "admin1");

			expectPostNotFound(api.report(admin1, "POST", postId, "SPAM"));
		}
	}

	@Nested
	@DisplayName("자동 숨김 (D10)")
	class AutoHide {

		@Test
		@DisplayName("글의 처리 대기 신고가 3건이 되면 숨겨진다. 작성자에게는 hidden: true, 다른 사람에게는 404이고 목록에서 빠진다")
		void hidesPost() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			api.report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			api.report(guardian1, "POST", postId, "ABUSE").andExpect(status().isOk());
			assertThat(api.postRow(postId).get("HIDDEN_AT")).isNull();

			api.report(other1, "POST", postId, "OTHER", "이상해요").andExpect(status().isOk());

			Map<String, Object> row = api.postRow(postId);
			assertThat(row.get("HIDDEN_AT")).isNotNull();
			assertThat(row.get("DELETED_AT")).isNull();
			assertThat(row.get("EDITED_AT")).isNull();
			assertThat(api.reportRows("POST", postId)).extracting(r -> r.get("STATUS"))
					.containsOnly("PENDING").hasSize(3);

			api.postDetail(patient1, postId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.hidden").value(true));
			expectPostNotFound(api.postDetail(patient2, postId));
			expectPostNotFound(api.postDetail(admin1, postId));
			mockMvc.perform(get(POSTS).param("board", "FREE").header("Authorization", patient2))
					.andExpect(jsonPath("$.data.posts", hasSize(0)))
					.andExpect(jsonPath("$.data.totalCount").value(0));
			mockMvc.perform(get(POSTS).param("board", "FREE").header("Authorization", patient1))
					.andExpect(jsonPath("$.data.posts", hasSize(1)))
					.andExpect(jsonPath("$.data.posts[0].hidden").value(true));
		}

		@Test
		@DisplayName("댓글의 처리 대기 신고가 3건이 되면 숨겨진다. 작성자에게만 보이고 다른 사람의 목록에서는 빠진다")
		void hidesComment() throws Exception {
			Long postId = api.postId(patient3, "FREE");
			Long commentId = api.commentId(patient1, postId);
			api.report(patient2, "COMMENT", commentId, "SPAM").andExpect(status().isOk());
			api.report(guardian1, "COMMENT", commentId, "SPAM").andExpect(status().isOk());
			assertThat(api.commentRow(commentId).get("HIDDEN_AT")).isNull();

			api.report(admin1, "COMMENT", commentId, "PRIVACY").andExpect(status().isOk());

			assertThat(api.commentRow(commentId).get("HIDDEN_AT")).isNotNull();
			assertThat(api.commentRow(commentId).get("DELETED_AT")).isNull();
			assertThat(api.postRow(postId).get("HIDDEN_AT")).isNull();
			api.comments(patient1, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].hidden").value(true))
					.andExpect(jsonPath("$.data[0].content").value("댓글"));
			api.comments(patient2, postId).andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("답글이 있는 댓글이 숨겨지면 다른 사람에게는 자리만 남는다 (4.2)")
		void commentWithReplies() throws Exception {
			Long postId = api.postId(patient3, "FREE");
			Long commentId = api.commentId(patient1, postId);
			api.replyId(patient3, postId, commentId);

			reportThreeTimes("COMMENT", commentId);

			api.comments(patient2, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].hidden").value(true))
					.andExpect(jsonPath("$.data[0].content").value(nullValue()))
					.andExpect(jsonPath("$.data[0].author").value(nullValue()))
					.andExpect(jsonPath("$.data[0].replies", hasSize(1)));
		}

		@Test
		@DisplayName("답글도 3건이 되면 숨겨지고 부모 댓글은 그대로다")
		void reply() throws Exception {
			Long postId = api.postId(patient3, "FREE");
			Long parentId = api.commentId(patient3, postId);
			Long replyId = api.replyId(patient1, postId, parentId);

			reportThreeTimes("COMMENT", replyId);

			assertThat(api.commentRow(replyId).get("HIDDEN_AT")).isNotNull();
			assertThat(api.commentRow(parentId).get("HIDDEN_AT")).isNull();
			api.comments(patient2, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].replies", hasSize(0)));
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"ACCEPTED", "DISMISSED"})
		@DisplayName("처리된 신고는 세지 않는다. 처리 대기 신고만 3건이 되어야 숨겨진다")
		void onlyPendingCounts(String status) throws Exception {
			Long postId = api.postId(patient1, "FREE");
			api.report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			api.report(patient3, "POST", postId, "SPAM").andExpect(status().isOk());
			jdbc.update("update community_report set status = ?", status);

			api.report(guardian1, "POST", postId, "SPAM").andExpect(status().isOk());
			api.report(other1, "POST", postId, "SPAM").andExpect(status().isOk());
			assertThat(api.postRow(postId).get("HIDDEN_AT")).isNull();

			api.report(admin1, "POST", postId, "SPAM").andExpect(status().isOk());
			assertThat(api.postRow(postId).get("HIDDEN_AT")).isNotNull();
		}

		@Test
		@DisplayName("다른 대상에 대한 신고는 세지 않는다. 같은 id의 댓글 신고도 글 신고와 따로 센다")
		void otherTargetsNotCounted() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			Long otherPostId = api.postId(patient1, "FREE");
			api.report(patient2, "POST", otherPostId, "SPAM").andExpect(status().isOk());
			api.report(patient3, "POST", otherPostId, "SPAM").andExpect(status().isOk());
			insertPendingReport("patient2", "COMMENT", postId);
			insertPendingReport("patient3", "COMMENT", postId);

			api.report(guardian1, "POST", postId, "SPAM").andExpect(status().isOk());

			assertThat(api.postRow(postId).get("HIDDEN_AT")).isNull();
			assertThat(api.postRow(otherPostId).get("HIDDEN_AT")).isNull();
		}

		@Test
		@DisplayName("숨겨진 대상은 작성자만 볼 수 있어 4번째 신고는 404, 작성자는 400이다")
		void afterHidden() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			reportThreeTimes("POST", postId);

			expectPostNotFound(api.report(admin1, "POST", postId, "SPAM"));
			expectSelf(api.report(patient1, "POST", postId, "SPAM"));
			assertThat(api.reportRows("POST", postId)).hasSize(3);
		}

		@Test
		@DisplayName("자동으로 숨겨진 내 글은 수정할 수 없고 삭제는 된다 (D8)")
		void authorAfterHidden() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			reportThreeTimes("POST", postId);

			mockMvc.perform(put(POSTS + "/" + postId)
							.header("Authorization", patient1).contentType(MediaType.APPLICATION_JSON)
							.content("{\"title\": \"고친 제목\", \"content\": \"고친 본문\"}"))
					.andExpect(status().isBadRequest());
			mockMvc.perform(delete(POSTS + "/" + postId)
							.header("Authorization", patient1))
					.andExpect(status().isOk());
		}
	}

	@Nested
	@DisplayName("동시성 (6.1, 6.2)")
	class Concurrent {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("1건이 있는 대상에 서로 다른 2명의 신고가 대상 잠금을 함께 기다렸다가 들어가도 숨겨진다")
		void twoReportersWhileLocked(String type) throws Exception {
			Long id = target(type);
			api.report(patient2, type, id, "SPAM").andExpect(status().isOk());

			List<MvcResult> results = runWhileLocked(type, id, List.of(
					() -> api.report(guardian1, type, id, "SPAM"),
					() -> api.report(other1, type, id, "SPAM")));

			assertThat(results).extracting(r -> r.getResponse().getStatus()).containsExactly(200, 200);
			assertThat(api.targetRow(type, id).get("HIDDEN_AT")).isNotNull();
			assertThat(api.reportRows(type, id)).extracting(r -> r.get("STATUS")).containsOnly("PENDING").hasSize(3);
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("1건이 있는 글에 서로 다른 2명이 동시에 신고해도 숨겨진다")
		void twoReportersRace() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			api.report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());

			List<MvcResult> results = runConcurrently(List.of(
					() -> api.report(guardian1, "POST", postId, "SPAM"),
					() -> api.report(other1, "POST", postId, "SPAM")));

			assertThat(results).extracting(r -> r.getResponse().getStatus()).containsExactly(200, 200);
			assertThat(api.postRow(postId).get("HIDDEN_AT")).isNotNull();
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("1건이 있는 댓글에 서로 다른 2명이 동시에 신고해도 숨겨진다")
		void twoReportersRaceComment() throws Exception {
			Long postId = api.postId(patient3, "FREE");
			Long commentId = api.commentId(patient1, postId);
			api.report(patient2, "COMMENT", commentId, "SPAM").andExpect(status().isOk());

			List<MvcResult> results = runConcurrently(List.of(
					() -> api.report(guardian1, "COMMENT", commentId, "SPAM"),
					() -> api.report(other1, "COMMENT", commentId, "SPAM")));

			assertThat(results).extracting(r -> r.getResponse().getStatus()).containsExactly(200, 200);
			assertThat(api.commentRow(commentId).get("HIDDEN_AT")).isNotNull();
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("같은 사람의 신고 2개가 대상 잠금을 함께 기다렸다가 들어가면 1건만 저장되고 나머지는 409 이미 신고함이다")
		void sameReporterWhileLocked(String type) throws Exception {
			Long id = target(type);

			List<MvcResult> results = runWhileLocked(type, id, List.of(
					() -> api.report(patient2, type, id, "SPAM"),
					() -> api.report(patient2, type, id, "ABUSE")));

			assertThat(results).extracting(r -> r.getResponse().getStatus()).containsExactlyInAnyOrder(200, 409);
			MvcResult conflict = results.stream().filter(r -> r.getResponse().getStatus() == 409).findFirst().orElseThrow();
			assertThat((String) JsonPath.read(conflict.getResponse().getContentAsString(), "$.message")).isEqualTo(MSG_DUPLICATE);
			assertThat(api.reportRows(type, id)).hasSize(1);
			assertThat(api.targetRow(type, id).get("HIDDEN_AT")).isNull();
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("같은 사람이 같은 대상을 동시에 두 번 신고해도 신고는 1건이고 하나는 409다")
		void sameReporterRace() throws Exception {
			Long postId = api.postId(patient1, "FREE");

			List<MvcResult> results = runConcurrently(List.of(
					() -> api.report(patient2, "POST", postId, "SPAM"),
					() -> api.report(patient2, "POST", postId, "SPAM")));

			assertThat(results).extracting(r -> r.getResponse().getStatus()).containsExactlyInAnyOrder(200, 409);
			assertThat(api.reportRows("POST", postId)).hasSize(1);
		}

		@Test
		@DisplayName("작성자의 수정이 글을 잠그고 있는 동안 온 3번째 신고는 기다렸다가 숨기고, 수정 내용과 숨김이 모두 남는다")
		void reportDuringEdit() throws Exception {
			Long postId = api.postId(patient1, "FREE");
			api.report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			api.report(patient3, "POST", postId, "SPAM").andExpect(status().isOk());

			List<MvcResult> results = runConcurrently(List.of(
					() -> mockMvc.perform(put(POSTS + "/" + postId)
							.header("Authorization", patient1).contentType(MediaType.APPLICATION_JSON)
							.content("{\"title\": \"고친 제목\", \"content\": \"고친 본문\"}")),
					() -> api.report(guardian1, "POST", postId, "SPAM")));

			assertThat(results.get(1).getResponse().getStatus()).isEqualTo(200);
			assertThat(results.get(0).getResponse().getStatus()).isIn(200, 400);
			Map<String, Object> row = api.postRow(postId);
			assertThat(row.get("HIDDEN_AT")).isNotNull();
			if (results.get(0).getResponse().getStatus() == 200) {
				assertThat(row.get("TITLE")).isEqualTo("고친 제목");
			} else {
				assertThat(row.get("TITLE")).isEqualTo("제목");
			}
		}

		/**
		 * 다른 트랜잭션에서 대상 행을 SELECT ... FOR UPDATE로 잠근 채 두고 requests를 한꺼번에 보낸다.
		 * requests가 모두 잠금을 기다리는 것을 H2 세션 목록(BLOCKER_ID)으로 확인한 뒤 커밋한다.
		 * 신고가 대상 행을 잠그지 않으면 기다리는 세션이 생기지 않아 실패한다. 결과를 requests 순서대로 돌려준다.
		 */
		private List<MvcResult> runWhileLocked(String type, Long id, List<Callable<ResultActions>> requests) throws Exception {
			String table = type.equals("POST") ? "community_post" : "community_comment";
			ExecutorService pool = Executors.newFixedThreadPool(requests.size() + 1);
			CountDownLatch locked = new CountDownLatch(1);
			CountDownLatch release = new CountDownLatch(1);
			try {
				Future<?> holder = pool.submit(() -> tx.executeWithoutResult(s -> {
					jdbc.queryForObject("select id from " + table + " where id = ? for update", Long.class, id);
					locked.countDown();
					try {
						if (!release.await(30, TimeUnit.SECONDS)) {
							throw new IllegalStateException("커밋 신호가 오지 않았다");
						}
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
						throw new IllegalStateException(e);
					}
				}));
				assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

				List<Future<ResultActions>> responses = new ArrayList<>();
				for (Callable<ResultActions> request : requests) {
					responses.add(pool.submit(request));
				}
				try {
					waitUntilBlocked(requests.size());
				} finally {
					release.countDown();
				}
				holder.get(30, TimeUnit.SECONDS);
				List<MvcResult> results = new ArrayList<>();
				for (Future<ResultActions> response : responses) {
					results.add(response.get(30, TimeUnit.SECONDS).andReturn());
				}
				return results;
			} finally {
				release.countDown();
				pool.shutdownNow();
			}
		}

		/** 잠금을 기다리는 세션이 count개가 될 때까지 기다린다. 5초 안에 되지 않으면 실패한다. */
		private void waitUntilBlocked(int count) throws InterruptedException {
			long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
			while (System.nanoTime() < deadline) {
				Integer blocked = jdbc.queryForObject(
						"select count(*) from information_schema.sessions where blocker_id is not null", Integer.class);
				if (blocked != null && blocked >= count) {
					return;
				}
				Thread.sleep(5);
			}
			fail("요청 " + count + "개가 모두 잠금을 기다리지 않았다");
		}

		/** 요청을 한꺼번에 보내고 결과를 요청 순서대로 모은다. */
		private List<MvcResult> runConcurrently(List<Callable<ResultActions>> requests) throws Exception {
			ExecutorService pool = Executors.newFixedThreadPool(requests.size());
			CountDownLatch ready = new CountDownLatch(requests.size());
			CountDownLatch start = new CountDownLatch(1);
			try {
				List<Future<ResultActions>> futures = new ArrayList<>();
				for (Callable<ResultActions> request : requests) {
					futures.add(pool.submit(() -> {
						ready.countDown();
						start.await();
						return request.call();
					}));
				}
				ready.await();
				start.countDown();
				List<MvcResult> results = new ArrayList<>();
				for (Future<ResultActions> future : futures) {
					results.add(future.get(30, TimeUnit.SECONDS).andReturn());
				}
				return results;
			} finally {
				pool.shutdownNow();
			}
		}
	}

	// ---- 도우미 ----

	private String token(String who) {
		return switch (who) {
			case "patient1" -> patient1;
			case "patient2" -> patient2;
			case "patient3" -> patient3;
			case "guard1" -> guardian1;
			case "other1" -> other1;
			case "admin1" -> admin1;
			default -> throw new IllegalArgumentException(who);
		};
	}

	/** patient1이 자유게시판에 쓴 글 또는 그 글에 patient1이 단 댓글의 id */
	private Long target(String type) throws Exception {
		Long postId = api.postId(patient1, "FREE");
		return type.equals("POST") ? postId : api.commentId(patient1, postId);
	}

	/** patient2, guardian1, other1이 SPAM으로 한 번씩 신고한다. 세 번째에서 숨겨진다 */
	private void reportThreeTimes(String type, Long id) throws Exception {
		api.report(patient2, type, id, "SPAM").andExpect(status().isOk());
		api.report(guardian1, type, id, "SPAM").andExpect(status().isOk());
		api.report(other1, type, id, "SPAM").andExpect(status().isOk());
		assertThat(api.targetRow(type, id).get("HIDDEN_AT")).isNotNull();
	}

	private void expectPostNotFound(ResultActions result) throws Exception {
		expectError(result, 404, MSG_POST_NOT_FOUND);
	}

	private void expectCommentNotFound(ResultActions result) throws Exception {
		expectError(result, 404, MSG_COMMENT_NOT_FOUND);
	}

	private void expectDuplicate(ResultActions result) throws Exception {
		expectError(result, 409, MSG_DUPLICATE);
	}

	private void expectSelf(ResultActions result) throws Exception {
		expectError(result, 400, MSG_SELF);
	}

	private void expectDetailRequired(ResultActions result) throws Exception {
		expectError(result, 400, MSG_DETAIL_REQUIRED);
	}

	/** API로는 만들 수 없는 신고(대상 행이 없는 대상)를 DB에 직접 넣는다 */
	private void insertPendingReport(String reporter, String type, Long id) {
		jdbc.update("""
				insert into community_report (reporter_id, target_type, target_id, reason, status, created_at, updated_at)
				values (?, ?, ?, 'SPAM', 'PENDING', ?, ?)
				""", api.userId(reporter), type, id, SOME_TIME, SOME_TIME);
	}
}
