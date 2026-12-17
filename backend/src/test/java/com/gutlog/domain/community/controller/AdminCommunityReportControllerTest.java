package com.gutlog.domain.community.controller;

import com.gutlog.domain.community.repository.CommunityCommentRepository;
import com.gutlog.domain.community.repository.CommunityPostRepository;
import com.gutlog.domain.community.repository.CommunityReportRepository;
import com.gutlog.domain.user.repository.UserRepository;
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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 관리자 신고 목록과 처리(숨김 확정·기각·되살리기) API 통합 테스트 (C08, design.md 3.2, 5.5, 6.1, D2, D10, Q19).
 * 회원가입·로그인·글쓰기·댓글·신고는 실제 API로 하고, 관리자는 회원가입으로 만들 수 없어 DB에서 권한을 바꾼다.
 * 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminCommunityReportControllerTest {

	private static final String ADMIN_REPORTS = "/api/admin/community/reports";
	private static final String REPORTS = "/api/community/reports";
	private static final String POSTS = "/api/community/posts";
	private static final String MSG_TARGET_NOT_FOUND = "처리할 신고를 찾을 수 없습니다.";
	private static final String MSG_ADMIN_REQUIRED = "권한이 없습니다.";
	private static final String DATE_TIME = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}";
	private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;
	@Autowired TransactionTemplate tx;
	@Autowired UserRepository userRepository;
	@Autowired CommunityPostRepository postRepository;
	@Autowired CommunityCommentRepository commentRepository;
	@Autowired CommunityReportRepository reportRepository;

	/** 환자 3명, 보호자, 기타, 관리자(역할은 환자). 대상 글·댓글은 주로 patient1이 쓰고, patient2·guardian1·other1이 신고한다 */
	String patient1;
	String patient2;
	String patient3;
	String guardian1;
	String other1;
	String admin1;

	@BeforeEach
	void setUp() throws Exception {
		patient1 = signupAndLogin("patient1", "PATIENT");
		patient2 = signupAndLogin("patient2", "PATIENT");
		patient3 = signupAndLogin("patient3", "PATIENT");
		guardian1 = signupAndLogin("guard1", "GUARDIAN");
		other1 = signupAndLogin("other1", "OTHER");
		admin1 = signupAdminAndLogin("admin1");
	}

	@AfterEach
	void cleanUp() {
		reportRepository.deleteAllInBatch();
		jdbc.update("update community_comment set parent_id = null");
		commentRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		userRepository.deleteAllInBatch();
	}

	@Nested
	@DisplayName("관리자만 (3.2, D2)")
	class Access {

		@ParameterizedTest(name = "{0} {1}")
		@CsvSource({
				"patient1, list", "patient1, hide", "patient1, dismiss", "patient1, restore",
				"guard1, list", "guard1, hide", "guard1, dismiss", "guard1, restore",
				"other1, list", "other1, hide", "other1, dismiss", "other1, restore"})
		@DisplayName("일반 사용자가 관리자 신고 API를 부르면 403이고 아무것도 바뀌지 않는다")
		void notAdmin(String who, String action) throws Exception {
			Long postId = createPost(patient1, "FREE");
			reportThreeTimes("POST", postId);

			call(token(who), action, "POST", postId).andExpect(status().isForbidden());

			assertUntouchedAutoHidden("POST", postId);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"list", "hide", "dismiss", "restore"})
		@DisplayName("토큰이 없으면 401이다")
		void unauthenticated(String action) throws Exception {
			Long postId = createPost(patient1, "FREE");
			reportThreeTimes("POST", postId);

			call(null, action, "POST", postId).andExpect(status().isUnauthorized());

			assertUntouchedAutoHidden("POST", postId);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"list", "hide", "dismiss", "restore"})
		@DisplayName("관리자 토큰이라도 DB에서 관리자가 아니게 됐으면 403 권한 없음이고 아무것도 바뀌지 않는다")
		void demotedAdmin(String action) throws Exception {
			Long postId = createPost(patient1, "FREE");
			reportThreeTimes("POST", postId);
			jdbc.update("update users set authority = 'USER' where username = 'admin1'");

			expectError(call(admin1, action, "POST", postId), 403, MSG_ADMIN_REQUIRED);

			assertUntouchedAutoHidden("POST", postId);
		}

		@ParameterizedTest(name = "역할 {0}")
		@ValueSource(strings = {"PATIENT", "GUARDIAN", "OTHER"})
		@DisplayName("관리자는 역할과 관계없이 목록을 보고 처리할 수 있다")
		void adminWithAnyRole(String role) throws Exception {
			jdbc.update("update users set role = ? where username = 'admin1'", role);
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());

			list(admin1, "PENDING").andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(1)));
			process(admin1, "dismiss", "POST", postId).andExpect(status().isOk());
			assertThat(statuses("POST", postId)).containsExactly("DISMISSED");
		}

		/** 3건으로 자동 숨겨진 뒤 그대로인지. 처리됐다면 숨김이 풀리거나 신고 상태가 바뀐다 */
		private void assertUntouchedAutoHidden(String type, Long id) {
			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNotNull();
			assertThat(reportRows(type, id)).allSatisfy(r -> {
				assertThat(r.get("STATUS")).isEqualTo("PENDING");
				assertThat(r.get("HANDLED_BY")).isNull();
				assertThat(r.get("HANDLED_AT")).isNull();
			});
		}
	}

	@Nested
	@DisplayName("처리 대기 목록 (5.5, Q19)")
	class PendingList {

		@Test
		@DisplayName("신고가 없으면 빈 목록이다")
		void empty() throws Exception {
			createPost(patient1, "FREE");

			list(admin1, "PENDING").andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("글의 신고가 대상별로 한 줄로 묶이고 내용·작성자·건수·기타 상세·마지막 신고 시각이 나온다. 신고자는 나오지 않는다")
		void post() throws Exception {
			Long postId = createPost(patient1, "PATIENT");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			report(patient3, "POST", postId, "OTHER", "광고 링크가 있어요").andExpect(status().isOk());

			list(admin1, "PENDING").andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].targetType").value("POST"))
					.andExpect(jsonPath("$.data[0].targetId").value(postId))
					.andExpect(jsonPath("$.data[0].postId").value(postId))
					.andExpect(jsonPath("$.data[0].board").value("PATIENT"))
					.andExpect(jsonPath("$.data[0].title").value("제목"))
					.andExpect(jsonPath("$.data[0].content").value("본문"))
					.andExpect(jsonPath("$.data[0].author.nickname").value("patient1"))
					.andExpect(jsonPath("$.data[0].author.role").value("PATIENT"))
					.andExpect(jsonPath("$.data[0].author.admin").value(false))
					.andExpect(jsonPath("$.data[0].author.id").doesNotExist())
					.andExpect(jsonPath("$.data[0].author.ibdType").doesNotExist())
					.andExpect(jsonPath("$.data[0].hidden").value(false))
					.andExpect(jsonPath("$.data[0].deleted").value(false))
					.andExpect(jsonPath("$.data[0].pendingCount").value(2))
					.andExpect(jsonPath("$.data[0].reasonCounts.ABUSE").value(0))
					.andExpect(jsonPath("$.data[0].reasonCounts.SPAM").value(1))
					.andExpect(jsonPath("$.data[0].reasonCounts.MISINFORMATION").value(0))
					.andExpect(jsonPath("$.data[0].reasonCounts.PRIVACY").value(0))
					.andExpect(jsonPath("$.data[0].reasonCounts.OTHER").value(1))
					.andExpect(jsonPath("$.data[0].otherDetails", hasSize(1)))
					.andExpect(jsonPath("$.data[0].otherDetails[0]").value("광고 링크가 있어요"))
					.andExpect(jsonPath("$.data[0].reporter").doesNotExist())
					.andExpect(jsonPath("$.data[0].reporters").doesNotExist())
					.andExpect(jsonPath("$.data[0].lastReportedAt").value(lastCreatedAt("POST", postId)));
		}

		@Test
		@DisplayName("댓글은 title이 null이고 postId·board는 댓글이 달린 글의 값이다")
		void comment() throws Exception {
			Long postId = createPost(patient3, "QUESTION");
			Long commentId = commentId(patient1, postId);
			report(patient2, "COMMENT", commentId, "ABUSE").andExpect(status().isOk());

			list(admin1, "PENDING").andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].targetType").value("COMMENT"))
					.andExpect(jsonPath("$.data[0].targetId").value(commentId))
					.andExpect(jsonPath("$.data[0].postId").value(postId))
					.andExpect(jsonPath("$.data[0].board").value("QUESTION"))
					.andExpect(jsonPath("$.data[0].title").value(nullValue()))
					.andExpect(jsonPath("$.data[0].content").value("댓글"))
					.andExpect(jsonPath("$.data[0].author.nickname").value("patient1"))
					.andExpect(jsonPath("$.data[0].pendingCount").value(1))
					.andExpect(jsonPath("$.data[0].reasonCounts.ABUSE").value(1))
					.andExpect(jsonPath("$.data[0].otherDetails", hasSize(0)))
					.andExpect(jsonPath("$.data[0].lastReportedAt").value(lastCreatedAt("COMMENT", commentId)));
		}

		@Test
		@DisplayName("관리자가 쓴 글이면 author.admin이 true다")
		void adminAuthor() throws Exception {
			Long postId = createPost(admin1, "INFO");
			report(patient2, "POST", postId, "MISINFORMATION").andExpect(status().isOk());

			list(admin1, "PENDING").andExpect(jsonPath("$.data[0].author.admin").value(true));
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("3건으로 자동 숨겨진 대상은 처리 전이라 목록에 hidden: true로 나오고, 숨긴 내용도 관리자에게 보인다")
		void autoHidden(String type) throws Exception {
			Long id = target(type);
			reportThreeTimes(type, id);

			list(admin1, "PENDING")
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].hidden").value(true))
					.andExpect(jsonPath("$.data[0].pendingCount").value(3))
					.andExpect(jsonPath("$.data[0].reasonCounts.SPAM").value(3))
					.andExpect(jsonPath("$.data[0].content").value(type.equals("POST") ? "본문" : "댓글"));
		}

		@Test
		@DisplayName("마지막 신고가 최근인 대상부터 나온다")
		void order() throws Exception {
			Long a = createPost(patient1, "FREE");
			Long b = createPost(patient1, "FREE");
			Long c = commentId(patient1, a);
			report(patient2, "POST", a, "SPAM").andExpect(status().isOk());
			report(patient2, "POST", b, "SPAM").andExpect(status().isOk());
			report(patient2, "COMMENT", c, "SPAM").andExpect(status().isOk());
			report(guardian1, "POST", a, "SPAM").andExpect(status().isOk());

			assertThat(listed(admin1, "PENDING")).containsExactly("POST:" + a, "COMMENT:" + c, "POST:" + b);
		}

		@Test
		@DisplayName("숨김 확정·기각으로 처리 대기 신고가 없어진 대상은 빠진다")
		void excludesProcessed() throws Exception {
			Long dismissed = createPost(patient1, "FREE");
			Long accepted = createPost(patient1, "FREE");
			Long pending = createPost(patient1, "FREE");
			report(patient2, "POST", dismissed, "SPAM").andExpect(status().isOk());
			report(patient2, "POST", accepted, "SPAM").andExpect(status().isOk());
			report(patient2, "POST", pending, "SPAM").andExpect(status().isOk());
			process(admin1, "dismiss", "POST", dismissed).andExpect(status().isOk());
			process(admin1, "hide", "POST", accepted).andExpect(status().isOk());

			assertThat(listed(admin1, "PENDING")).containsExactly("POST:" + pending);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("작성자가 지운 대상도 deleted: true로 내용과 함께 남는다")
		void deleted(String type) throws Exception {
			Long id = target(type);
			report(patient2, type, id, "SPAM").andExpect(status().isOk());
			mockMvc.perform(delete((type.equals("POST") ? POSTS : "/api/community/comments") + "/" + id)
					.header("Authorization", patient1)).andExpect(status().isOk());

			list(admin1, "PENDING")
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].deleted").value(true))
					.andExpect(jsonPath("$.data[0].content").value(type.equals("POST") ? "본문" : "댓글"));
		}

		@Test
		@DisplayName("기각된 신고는 건수·기타 상세·마지막 신고 시각에서 빠진다")
		void dismissedNotCounted() throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			report(guardian1, "POST", postId, "OTHER", "예전 사유").andExpect(status().isOk());
			process(admin1, "dismiss", "POST", postId).andExpect(status().isOk());
			report(patient3, "POST", postId, "ABUSE").andExpect(status().isOk());

			list(admin1, "PENDING")
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].pendingCount").value(1))
					.andExpect(jsonPath("$.data[0].reasonCounts.SPAM").value(0))
					.andExpect(jsonPath("$.data[0].reasonCounts.OTHER").value(0))
					.andExpect(jsonPath("$.data[0].reasonCounts.ABUSE").value(1))
					.andExpect(jsonPath("$.data[0].otherDetails", hasSize(0)))
					.andExpect(jsonPath("$.data[0].lastReportedAt").value(lastCreatedAt("POST", postId)));
		}

		@Test
		@DisplayName("기타 상세는 대상별로 오래된 순이고 다른 대상의 것은 섞이지 않는다")
		void otherDetails() throws Exception {
			Long a = createPost(patient1, "FREE");
			Long b = createPost(patient1, "FREE");
			report(patient2, "POST", a, "OTHER", "첫째").andExpect(status().isOk());
			report(patient2, "POST", b, "OTHER", "다른 글").andExpect(status().isOk());
			report(guardian1, "POST", a, "OTHER", "둘째").andExpect(status().isOk());

			list(admin1, "PENDING")
					.andExpect(jsonPath("$.data[0].targetId").value(a))
					.andExpect(jsonPath("$.data[0].otherDetails", hasSize(2)))
					.andExpect(jsonPath("$.data[0].otherDetails[0]").value("첫째"))
					.andExpect(jsonPath("$.data[0].otherDetails[1]").value("둘째"))
					.andExpect(jsonPath("$.data[0].reasonCounts.OTHER").value(2))
					.andExpect(jsonPath("$.data[1].targetId").value(b))
					.andExpect(jsonPath("$.data[1].otherDetails[0]").value("다른 글"));
		}

		@ParameterizedTest(name = "status={0}")
		@ValueSource(strings = {"ALL", "pending", "ACCEPTED", ""})
		@DisplayName("status가 PENDING·HIDDEN이 아니면 400이다")
		void invalidStatus(String status) throws Exception {
			mockMvc.perform(get(ADMIN_REPORTS).param("status", status).header("Authorization", admin1))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false));
		}

		@Test
		@DisplayName("status가 없으면 400이다")
		void missingStatus() throws Exception {
			mockMvc.perform(get(ADMIN_REPORTS).header("Authorization", admin1))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false));
		}
	}

	@Nested
	@DisplayName("숨김 목록 (5.5)")
	class HiddenList {

		@Test
		@DisplayName("지금 숨겨진 대상만 나온다. 숨김 확정한 대상은 pendingCount 0이고 확정된 신고가 사유별 건수에 든다")
		void onlyHidden() throws Exception {
			Long autoHidden = createPost(patient1, "FREE");
			Long adminHidden = createPost(patient1, "FREE");
			Long notHidden = createPost(patient1, "FREE");
			Long dismissed = createPost(patient1, "FREE");
			reportThreeTimes("POST", autoHidden);
			report(patient2, "POST", adminHidden, "PRIVACY").andExpect(status().isOk());
			process(admin1, "hide", "POST", adminHidden).andExpect(status().isOk());
			report(patient2, "POST", notHidden, "SPAM").andExpect(status().isOk());
			reportThreeTimes("POST", dismissed);
			process(admin1, "dismiss", "POST", dismissed).andExpect(status().isOk());

			assertThat(listed(admin1, "HIDDEN")).containsExactly("POST:" + adminHidden, "POST:" + autoHidden);
			list(admin1, "HIDDEN")
					.andExpect(jsonPath("$.data[0].hidden").value(true))
					.andExpect(jsonPath("$.data[0].pendingCount").value(0))
					.andExpect(jsonPath("$.data[0].reasonCounts.PRIVACY").value(1))
					.andExpect(jsonPath("$.data[1].pendingCount").value(3));
		}

		@Test
		@DisplayName("숨겨진 댓글도 나온다")
		void comment() throws Exception {
			Long commentId = target("COMMENT");
			reportThreeTimes("COMMENT", commentId);

			assertThat(listed(admin1, "HIDDEN")).containsExactly("COMMENT:" + commentId);
		}

		@Test
		@DisplayName("숨겨진 뒤 작성자가 지운 대상도 deleted: true로 나온다")
		void hiddenAndDeleted() throws Exception {
			Long postId = createPost(patient1, "FREE");
			reportThreeTimes("POST", postId);
			mockMvc.perform(delete(POSTS + "/" + postId).header("Authorization", patient1)).andExpect(status().isOk());

			list(admin1, "HIDDEN")
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].hidden").value(true))
					.andExpect(jsonPath("$.data[0].deleted").value(true));
		}

		@Test
		@DisplayName("되살린 대상은 숨김 목록과 처리 대기 목록 모두에서 빠진다")
		void restored() throws Exception {
			Long postId = createPost(patient1, "FREE");
			reportThreeTimes("POST", postId);
			process(admin1, "restore", "POST", postId).andExpect(status().isOk());

			list(admin1, "HIDDEN").andExpect(jsonPath("$.data", hasSize(0)));
			list(admin1, "PENDING").andExpect(jsonPath("$.data", hasSize(0)));
		}
	}

	@Nested
	@DisplayName("숨김 확정 hide (5.5)")
	class Hide {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("대상을 숨기고 처리 대기 신고를 ACCEPTED로 바꾸며 처리자와 시각을 남긴다")
		void hides(String type) throws Exception {
			Long id = target(type);
			report(patient2, type, id, "SPAM").andExpect(status().isOk());
			report(guardian1, type, id, "ABUSE").andExpect(status().isOk());
			LocalDateTime before = LocalDateTime.now().withNano(0);

			process(admin1, "hide", type, id).andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andExpect(jsonPath("$.data").value(nullValue()));

			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNotNull();
			assertThat(reportRows(type, id)).hasSize(2).allSatisfy(r -> {
				assertThat(r.get("STATUS")).isEqualTo("ACCEPTED");
				assertThat(r.get("HANDLED_BY")).isEqualTo(userId("admin1"));
				assertThat(((Timestamp) r.get("HANDLED_AT")).toLocalDateTime()).isAfterOrEqualTo(before);
			});
		}

		@Test
		@DisplayName("숨김 확정한 글은 다른 사람에게 404, 작성자에게는 hidden: true다")
		void visibility() throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());

			process(admin1, "hide", "POST", postId).andExpect(status().isOk());

			detail(patient2, postId).andExpect(status().isNotFound());
			detail(patient1, postId).andExpect(status().isOk()).andExpect(jsonPath("$.data.hidden").value(true));
		}

		@Test
		@DisplayName("이미 자동 숨겨진 대상은 처음 숨긴 시각을 그대로 두고 신고만 ACCEPTED로 바꾼다")
		void alreadyHidden() throws Exception {
			Long postId = createPost(patient1, "FREE");
			reportThreeTimes("POST", postId);
			Object hiddenAt = postRow(postId).get("HIDDEN_AT");

			process(admin1, "hide", "POST", postId).andExpect(status().isOk());

			assertThat(postRow(postId).get("HIDDEN_AT")).isEqualTo(hiddenAt);
			assertThat(statuses("POST", postId)).containsExactly("ACCEPTED", "ACCEPTED", "ACCEPTED");
		}

		@Test
		@DisplayName("예전에 기각된 신고와 다른 대상의 신고는 바꾸지 않는다")
		void onlyPendingOfTarget() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long otherPost = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			process(admin1, "dismiss", "POST", postId).andExpect(status().isOk());
			Object dismissedAt = reportRows("POST", postId).get(0).get("HANDLED_AT");
			report(patient3, "POST", postId, "SPAM").andExpect(status().isOk());
			report(patient2, "POST", otherPost, "SPAM").andExpect(status().isOk());

			process(admin1, "hide", "POST", postId).andExpect(status().isOk());

			List<Map<String, Object>> rows = reportRows("POST", postId);
			assertThat(rows.get(0).get("STATUS")).isEqualTo("DISMISSED");
			assertThat(rows.get(0).get("HANDLED_AT")).isEqualTo(dismissedAt);
			assertThat(rows.get(1).get("STATUS")).isEqualTo("ACCEPTED");
			assertThat(statuses("POST", otherPost)).containsExactly("PENDING");
			assertThat(postRow(otherPost).get("HIDDEN_AT")).isNull();
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("작성자가 지운 대상도 처리할 수 있다")
		void deleted(String type) throws Exception {
			Long id = target(type);
			report(patient2, type, id, "SPAM").andExpect(status().isOk());
			mockMvc.perform(delete((type.equals("POST") ? POSTS : "/api/community/comments") + "/" + id)
					.header("Authorization", patient1)).andExpect(status().isOk());

			process(admin1, "hide", type, id).andExpect(status().isOk());

			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNotNull();
			assertThat(targetRow(type, id).get("DELETED_AT")).isNotNull();
			assertThat(statuses(type, id)).containsExactly("ACCEPTED");
		}
	}

	@Nested
	@DisplayName("기각 dismiss (5.5, D10)")
	class Dismiss {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("자동 숨겨진 대상의 숨김을 풀고 처리 대기 신고를 DISMISSED로 바꾸며 처리자와 시각을 남긴다")
		void autoHidden(String type) throws Exception {
			Long id = target(type);
			reportThreeTimes(type, id);

			process(admin1, "dismiss", type, id).andExpect(status().isOk())
					.andExpect(jsonPath("$.data").value(nullValue()));

			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNull();
			assertThat(reportRows(type, id)).hasSize(3).allSatisfy(r -> {
				assertThat(r.get("STATUS")).isEqualTo("DISMISSED");
				assertThat(r.get("HANDLED_BY")).isEqualTo(userId("admin1"));
				assertThat(r.get("HANDLED_AT")).isNotNull();
			});
		}

		@Test
		@DisplayName("기각한 글은 다른 사람에게 다시 보인다")
		void visibleAgain() throws Exception {
			Long postId = createPost(patient1, "FREE");
			reportThreeTimes("POST", postId);
			detail(patient3, postId).andExpect(status().isNotFound());

			process(admin1, "dismiss", "POST", postId).andExpect(status().isOk());

			detail(patient3, postId).andExpect(status().isOk()).andExpect(jsonPath("$.data.hidden").value(false));
		}

		@Test
		@DisplayName("기각한 댓글은 다른 사람의 댓글 목록에 내용과 함께 다시 나온다")
		void commentVisibleAgain() throws Exception {
			Long postId = createPost(patient3, "FREE");
			Long commentId = commentId(patient1, postId);
			reportThreeTimes("COMMENT", commentId);
			comments(patient3, postId).andExpect(jsonPath("$.data", hasSize(0)));

			process(admin1, "dismiss", "COMMENT", commentId).andExpect(status().isOk());

			comments(patient3, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].content").value("댓글"))
					.andExpect(jsonPath("$.data[0].hidden").value(false));
		}

		@Test
		@DisplayName("숨겨지지 않은 대상도 기각할 수 있고 계속 보인다")
		void notHidden() throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());

			process(admin1, "dismiss", "POST", postId).andExpect(status().isOk());

			assertThat(postRow(postId).get("HIDDEN_AT")).isNull();
			assertThat(statuses("POST", postId)).containsExactly("DISMISSED");
		}
	}

	@Nested
	@DisplayName("되살리기 restore (5.5, D10)")
	class Restore {

		@Test
		@DisplayName("숨김 확정한 대상의 숨김을 풀고 ACCEPTED를 DISMISSED로 바꾸며 이전 처리자를 덮어쓴다")
		void accepted() throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			process(admin1, "hide", "POST", postId).andExpect(status().isOk());
			String admin2 = signupAdminAndLogin("admin2");

			process(admin2, "restore", "POST", postId).andExpect(status().isOk())
					.andExpect(jsonPath("$.data").value(nullValue()));

			assertThat(postRow(postId).get("HIDDEN_AT")).isNull();
			Map<String, Object> row = reportRows("POST", postId).get(0);
			assertThat(row.get("STATUS")).isEqualTo("DISMISSED");
			assertThat(row.get("HANDLED_BY")).isEqualTo(userId("admin2"));
			assertThat(row.get("HANDLED_AT")).isNotNull();
			detail(patient2, postId).andExpect(status().isOk());
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("자동 숨겨진 대상(처리 전 PENDING)도 되살리면 PENDING이 DISMISSED가 되어 새 신고 1건으로 다시 숨겨지지 않는다")
		void autoHidden(String type) throws Exception {
			Long id = target(type);
			reportThreeTimes(type, id);

			process(admin1, "restore", type, id).andExpect(status().isOk());

			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNull();
			assertThat(reportRows(type, id)).hasSize(3).allSatisfy(r -> {
				assertThat(r.get("STATUS")).isEqualTo("DISMISSED");
				assertThat(r.get("HANDLED_BY")).isEqualTo(userId("admin1"));
			});

			report(patient3, type, id, "SPAM").andExpect(status().isOk());
			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNull();
		}

		@Test
		@DisplayName("예전에 기각된 신고는 바꾸지 않는다")
		void previouslyDismissed() throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			process(admin1, "dismiss", "POST", postId).andExpect(status().isOk());
			Object dismissedAt = reportRows("POST", postId).get(0).get("HANDLED_AT");
			report(patient3, "POST", postId, "SPAM").andExpect(status().isOk());
			process(admin1, "hide", "POST", postId).andExpect(status().isOk());
			String admin2 = signupAdminAndLogin("admin2");

			process(admin2, "restore", "POST", postId).andExpect(status().isOk());

			List<Map<String, Object>> rows = reportRows("POST", postId);
			assertThat(rows.get(0).get("HANDLED_BY")).isEqualTo(userId("admin1"));
			assertThat(rows.get(0).get("HANDLED_AT")).isEqualTo(dismissedAt);
			assertThat(rows.get(1).get("STATUS")).isEqualTo("DISMISSED");
			assertThat(rows.get(1).get("HANDLED_BY")).isEqualTo(userId("admin2"));
		}
	}

	@Nested
	@DisplayName("처리 뒤 다시 숨김 (D10)")
	class HideAgain {

		@ParameterizedTest(name = "{0} 뒤 {1}")
		@CsvSource({"dismiss, POST", "dismiss, COMMENT", "restore, POST", "restore, COMMENT"})
		@DisplayName("자동 숨김을 기각하거나 되살리면 새 신고 3건이 쌓여야 다시 숨겨지고, 예전 신고자는 다시 신고할 수 없다")
		void afterAutoHidden(String action, String type) throws Exception {
			Long id = target(type);
			reportThreeTimes(type, id);
			process(admin1, action, type, id).andExpect(status().isOk());
			String patient4 = signupAndLogin("patient4", "PATIENT");
			String guardian2 = signupAndLogin("guard2", "GUARDIAN");

			report(patient2, type, id, "SPAM").andExpect(status().isConflict());
			report(patient3, type, id, "SPAM").andExpect(status().isOk());
			report(patient4, type, id, "SPAM").andExpect(status().isOk());
			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNull();
			report(guardian2, type, id, "SPAM").andExpect(status().isOk());
			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNotNull();
		}

		@Test
		@DisplayName("숨김 확정 뒤 되살리면 새 신고 3건이 쌓여야 다시 숨겨진다")
		void afterAcceptedRestore() throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			process(admin1, "hide", "POST", postId).andExpect(status().isOk());
			process(admin1, "restore", "POST", postId).andExpect(status().isOk());

			report(patient3, "POST", postId, "SPAM").andExpect(status().isOk());
			report(guardian1, "POST", postId, "SPAM").andExpect(status().isOk());
			assertThat(postRow(postId).get("HIDDEN_AT")).isNull();
			report(other1, "POST", postId, "SPAM").andExpect(status().isOk());
			assertThat(postRow(postId).get("HIDDEN_AT")).isNotNull();
		}
	}

	@Nested
	@DisplayName("처리할 신고 없음 404 (5.5)")
	class NotFound {

		@ParameterizedTest(name = "{0} {1}")
		@CsvSource({"hide, POST", "hide, COMMENT", "dismiss, POST", "dismiss, COMMENT"})
		@DisplayName("신고가 없는 대상에 hide·dismiss를 하면 404이고 바뀌지 않는다")
		void noReports(String action, String type) throws Exception {
			Long id = target(type);

			expectTargetNotFound(process(admin1, action, type, id));

			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNull();
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"hide", "dismiss"})
		@DisplayName("신고가 모두 기각된 대상에 hide·dismiss를 하면 404이고 신고는 바뀌지 않는다")
		void allDismissed(String action) throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			process(admin1, "dismiss", "POST", postId).andExpect(status().isOk());
			Object handledAt = reportRows("POST", postId).get(0).get("HANDLED_AT");

			expectTargetNotFound(process(admin1, action, "POST", postId));

			assertThat(postRow(postId).get("HIDDEN_AT")).isNull();
			assertThat(reportRows("POST", postId).get(0).get("HANDLED_AT")).isEqualTo(handledAt);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"hide", "dismiss"})
		@DisplayName("숨김 확정한 대상(대기 신고 없음)에 hide·dismiss를 하면 404이고 숨김이 그대로다")
		void accepted(String action) throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			process(admin1, "hide", "POST", postId).andExpect(status().isOk());

			expectTargetNotFound(process(admin1, action, "POST", postId));

			assertThat(postRow(postId).get("HIDDEN_AT")).isNotNull();
			assertThat(statuses("POST", postId)).containsExactly("ACCEPTED");
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("숨겨지지 않은 대상에 restore를 하면 처리 대기 신고가 있어도 404이고 바뀌지 않는다")
		void restoreNotHidden(String type) throws Exception {
			Long id = target(type);
			report(patient2, type, id, "SPAM").andExpect(status().isOk());

			expectTargetNotFound(process(admin1, "restore", type, id));

			assertThat(statuses(type, id)).containsExactly("PENDING");
			assertThat(reportRows(type, id).get(0).get("HANDLED_BY")).isNull();
		}

		@ParameterizedTest(name = "{0} {1}")
		@CsvSource({"hide, POST", "hide, COMMENT", "dismiss, POST", "dismiss, COMMENT", "restore, POST", "restore, COMMENT"})
		@DisplayName("없는 대상이면 404다")
		void notExists(String action, String type) throws Exception {
			expectTargetNotFound(process(admin1, action, type, 999_999L));
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"post", "USER", "1"})
		@DisplayName("targetType이 POST·COMMENT가 아니면 400이다")
		void invalidType(String type) throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());

			mockMvc.perform(patch(ADMIN_REPORTS + "/" + type + "/" + postId + "/hide").header("Authorization", admin1))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false));

			assertThat(statuses("POST", postId)).containsExactly("PENDING");
		}
	}

	@Nested
	@DisplayName("동시성 (6.1)")
	class Concurrent {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("2건이 있는 대상에 3번째 신고와 dismiss가 대상 잠금을 함께 기다렸다가 들어가도 숨김과 신고 상태가 맞는다")
		void reportAndDismissWhileLocked(String type) throws Exception {
			Long id = target(type);
			report(patient2, type, id, "SPAM").andExpect(status().isOk());
			report(guardian1, type, id, "SPAM").andExpect(status().isOk());

			List<MvcResult> results = runWhileLocked(type, id, List.of(
					() -> report(other1, type, id, "SPAM"),
					() -> process(admin1, "dismiss", type, id)));

			assertThat(results).extracting(r -> r.getResponse().getStatus()).containsExactly(200, 200);
			assertDismissConsistent(type, id);
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("2건이 있는 글에 3번째 신고와 dismiss가 동시에 와도 숨김과 신고 상태가 맞는다")
		void reportAndDismissRace() throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			report(guardian1, "POST", postId, "SPAM").andExpect(status().isOk());

			List<MvcResult> results = runConcurrently(List.of(
					() -> report(other1, "POST", postId, "SPAM"),
					() -> process(admin1, "dismiss", "POST", postId)));

			assertThat(results).extracting(r -> r.getResponse().getStatus()).containsExactly(200, 200);
			assertDismissConsistent("POST", postId);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"POST", "COMMENT"})
		@DisplayName("2건이 있는 대상에 3번째 신고와 hide가 대상 잠금을 함께 기다렸다가 들어가도 숨김과 신고 상태가 맞는다")
		void reportAndHideWhileLocked(String type) throws Exception {
			Long id = target(type);
			report(patient2, type, id, "SPAM").andExpect(status().isOk());
			report(guardian1, type, id, "SPAM").andExpect(status().isOk());

			List<MvcResult> results = runWhileLocked(type, id, List.of(
					() -> report(other1, type, id, "SPAM"),
					() -> process(admin1, "hide", type, id)));

			assertThat(results.get(1).getResponse().getStatus()).isEqualTo(200);
			assertHideConsistent(type, id, results.get(0).getResponse().getStatus());
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("2건이 있는 글에 3번째 신고와 hide가 동시에 와도 숨김과 신고 상태가 맞는다")
		void reportAndHideRace() throws Exception {
			Long postId = createPost(patient1, "FREE");
			report(patient2, "POST", postId, "SPAM").andExpect(status().isOk());
			report(guardian1, "POST", postId, "SPAM").andExpect(status().isOk());

			List<MvcResult> results = runConcurrently(List.of(
					() -> report(other1, "POST", postId, "SPAM"),
					() -> process(admin1, "hide", "POST", postId)));

			assertThat(results.get(1).getResponse().getStatus()).isEqualTo(200);
			assertHideConsistent("POST", postId, results.get(0).getResponse().getStatus());
		}

		/**
		 * 신고가 먼저면 3건으로 숨겨졌다가 기각되어 3건 모두 DISMISSED, 기각이 먼저면 2건 DISMISSED와 새 PENDING 1건이다.
		 * 어느 쪽이든 숨겨져 있지 않다. 잠금이 없으면 "숨겨졌는데 PENDING 1건"처럼 둘이 어긋날 수 있다.
		 */
		private void assertDismissConsistent(String type, Long id) {
			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNull();
			List<String> statuses = statuses(type, id);
			assertThat(statuses).hasSize(3);
			assertThat(statuses.subList(0, 2)).containsOnly("DISMISSED");
			assertThat(statuses.get(2)).isIn("DISMISSED", "PENDING");
		}

		/**
		 * 신고가 먼저면 3건으로 숨겨진 뒤 3건 모두 ACCEPTED, 숨김 확정이 먼저면 숨겨진 글이라 신고가 404이고 2건 ACCEPTED다.
		 * 어느 쪽이든 숨겨져 있고 처리 대기 신고가 남지 않는다.
		 */
		private void assertHideConsistent(String type, Long id, int reportStatus) {
			assertThat(reportStatus).isIn(200, 404);
			assertThat(targetRow(type, id).get("HIDDEN_AT")).isNotNull();
			assertThat(statuses(type, id)).hasSize(reportStatus == 200 ? 3 : 2).containsOnly("ACCEPTED");
		}

		/**
		 * 다른 트랜잭션에서 대상 행을 SELECT ... FOR UPDATE로 잠근 채 두고 requests를 한꺼번에 보낸다.
		 * requests가 모두 잠금을 기다리는 것을 H2 세션 목록(BLOCKER_ID)으로 확인한 뒤 커밋한다.
		 * 처리 API가 대상 행을 잠그지 않으면 기다리는 세션이 생기지 않아 실패한다. 결과를 requests 순서대로 돌려준다.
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
		Long postId = createPost(patient1, "FREE");
		return type.equals("POST") ? postId : commentId(patient1, postId);
	}

	/** patient2, guardian1, other1이 SPAM으로 한 번씩 신고한다. 세 번째에서 숨겨진다 */
	private void reportThreeTimes(String type, Long id) throws Exception {
		report(patient2, type, id, "SPAM").andExpect(status().isOk());
		report(guardian1, type, id, "SPAM").andExpect(status().isOk());
		report(other1, type, id, "SPAM").andExpect(status().isOk());
		assertThat(targetRow(type, id).get("HIDDEN_AT")).isNotNull();
	}

	/** action이 list면 PENDING 목록을 읽고, 아니면 그 처리를 한다. token이 null이면 Authorization 헤더 없이 보낸다 */
	private ResultActions call(String token, String action, String type, Long id) throws Exception {
		if (action.equals("list")) {
			return list(token, "PENDING");
		}
		return process(token, action, type, id);
	}

	private ResultActions list(String token, String status) throws Exception {
		var request = get(ADMIN_REPORTS).param("status", status);
		return mockMvc.perform(token == null ? request : request.header("Authorization", token));
	}

	/** 목록의 대상을 "POST:12"처럼 순서대로 돌려준다 */
	private List<String> listed(String token, String status) throws Exception {
		String body = list(token, status).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		List<String> types = JsonPath.read(body, "$.data[*].targetType");
		List<Number> ids = JsonPath.read(body, "$.data[*].targetId");
		List<String> result = new ArrayList<>();
		for (int i = 0; i < types.size(); i++) {
			result.add(types.get(i) + ":" + ids.get(i).longValue());
		}
		return result;
	}

	private ResultActions process(String token, String action, String type, Long id) throws Exception {
		var request = patch(ADMIN_REPORTS + "/" + type + "/" + id + "/" + action);
		return mockMvc.perform(token == null ? request : request.header("Authorization", token));
	}

	private void expectTargetNotFound(ResultActions result) throws Exception {
		expectError(result, 404, MSG_TARGET_NOT_FOUND);
	}

	private void expectError(ResultActions result, int status, String message) throws Exception {
		result.andExpect(status().is(status))
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.data").value(nullValue()))
				.andExpect(jsonPath("$.message").value(message));
	}

	private ResultActions report(String token, String type, Long id, String reason) throws Exception {
		return mockMvc.perform(post(REPORTS).header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON).content("""
						{"targetType": "%s", "targetId": %d, "reason": "%s"}
						""".formatted(type, id, reason)));
	}

	private ResultActions report(String token, String type, Long id, String reason, String detail) throws Exception {
		return mockMvc.perform(post(REPORTS).header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON).content("""
						{"targetType": "%s", "targetId": %d, "reason": "%s", "detail": "%s"}
						""".formatted(type, id, reason, detail)));
	}

	private List<Map<String, Object>> reportRows(String type, Long id) {
		return jdbc.queryForList("select * from community_report where target_type = ? and target_id = ? order by id", type, id);
	}

	/** 대상의 신고 상태를 신고 순서대로 */
	private List<String> statuses(String type, Long id) {
		return reportRows(type, id).stream().map(r -> (String) r.get("STATUS")).toList();
	}

	/** 기각되지 않은 신고 중 가장 최근 신고 시각을 응답 형식(초까지)으로 */
	private String lastCreatedAt(String type, Long id) {
		Timestamp last = jdbc.queryForObject("""
				select max(created_at) from community_report
				where target_type = ? and target_id = ? and status <> 'DISMISSED'
				""", Timestamp.class, type, id);
		String formatted = last.toLocalDateTime().format(FORMAT);
		assertThat(formatted).matches(DATE_TIME);
		return formatted;
	}

	private Long userId(String username) {
		return jdbc.queryForObject("select id from users where username = ?", Long.class, username);
	}

	private Map<String, Object> targetRow(String type, Long id) {
		return type.equals("POST") ? postRow(id) : commentRow(id);
	}

	private Map<String, Object> postRow(Long postId) {
		return jdbc.queryForMap("select * from community_post where id = ?", postId);
	}

	private Map<String, Object> commentRow(Long commentId) {
		return jdbc.queryForMap("select * from community_comment where id = ?", commentId);
	}

	/** 글을 쓰고 id를 돌려준다. */
	private Long createPost(String token, String board) throws Exception {
		return idOf(mockMvc.perform(post(POSTS).header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON).content("""
						{"board": "%s", "title": "제목", "content": "본문"}
						""".formatted(board))));
	}

	private Long commentId(String token, Long postId) throws Exception {
		return idOf(mockMvc.perform(post(POSTS + "/" + postId + "/comments").header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON).content("{\"content\": \"댓글\"}")));
	}

	private Long idOf(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	private ResultActions detail(String token, Long postId) throws Exception {
		return mockMvc.perform(get(POSTS + "/" + postId).header("Authorization", token));
	}

	private ResultActions comments(String token, Long postId) throws Exception {
		return mockMvc.perform(get(POSTS + "/" + postId + "/comments").header("Authorization", token));
	}

	/** 환자로 가입한 뒤 DB에서 관리자로 바꾸고 로그인한다. 토큰에 ADMIN 권한이 들어가도록 바꾼 다음에 로그인한다 */
	private String signupAdminAndLogin(String username) throws Exception {
		signup(username, "PATIENT");
		jdbc.update("update users set authority = 'ADMIN' where username = ?", username);
		return login(username);
	}

	private String signupAndLogin(String username, String role) throws Exception {
		signup(username, role);
		return login(username);
	}

	private void signup(String username, String role) throws Exception {
		String ibdType = role.equals("PATIENT") ? ", \"ibdType\": \"CROHNS_DISEASE\"" : "";
		mockMvc.perform(post("/api/users/signup").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123", "nickname": "%s", "role": "%s"%s}
						""".formatted(username, username, role, ibdType)))
				.andExpect(status().isOk());
	}

	private String login(String username) throws Exception {
		String body = mockMvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123"}
						""".formatted(username)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return "Bearer " + JsonPath.read(body, "$.data.accessToken");
	}
}
