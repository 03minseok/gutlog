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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 글 작성·상세·수정·삭제 API 통합 테스트 (C04, design.md 3.1, 3.2, 4.1, 4.3, 5.2, 6.1, D8, Q9~Q11).
 * 회원가입·로그인은 실제 API로 하고, 관리자는 회원가입으로 만들 수 없어 DB에서 권한을 바꾼다.
 * 숨김 API는 C07에서 만들므로, 숨긴 글은 DB에서 hidden_at을 직접 채워 만든다.
 * 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CommunityPostControllerTest {

	private static final String POSTS = "/api/community/posts";
	private static final String MSG_BOARD_NOT_FOUND = "게시판을 찾을 수 없습니다.";
	private static final String MSG_POST_NOT_FOUND = "게시글을 찾을 수 없습니다.";
	private static final String MSG_HIDDEN = "숨겨진 글이나 댓글에는 할 수 없는 작업입니다.";
	private static final String TIME_PATTERN = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}";

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;
	@Autowired TransactionTemplate tx;
	@Autowired UserRepository userRepository;
	@Autowired CommunityPostRepository postRepository;
	@Autowired CommunityCommentRepository commentRepository;
	@Autowired CommunityReportRepository reportRepository;

	/** 환자 2명, 보호자, 기타, 관리자(역할은 환자) */
	String patient1;
	String patient2;
	String guardian1;
	String other1;
	String admin1;

	@BeforeEach
	void setUp() throws Exception {
		patient1 = signupAndLogin("patient1", "PATIENT");
		patient2 = signupAndLogin("patient2", "PATIENT");
		guardian1 = signupAndLogin("guard1", "GUARDIAN");
		other1 = signupAndLogin("other1", "OTHER");
		signup("admin1", "PATIENT");
		jdbc.update("update users set authority = 'ADMIN' where username = ?", "admin1");
		admin1 = login("admin1");
	}

	@AfterEach
	void cleanUp() {
		reportRepository.deleteAllInBatch();
		commentRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		userRepository.deleteAllInBatch();
	}

	@Nested
	@DisplayName("글쓰기 권한 (3.1)")
	class CreatePermission {

		@ParameterizedTest(name = "{0}가 {1} 게시판에 쓰면 200")
		@CsvSource({
				"patient1, FREE", "patient1, PATIENT", "patient1, QUESTION",
				"guard1, FREE", "guard1, GUARDIAN", "guard1, QUESTION",
				"other1, FREE", "other1, QUESTION",
				"admin1, FREE", "admin1, PATIENT", "admin1, GUARDIAN", "admin1, INFO", "admin1, QUESTION"})
		@DisplayName("쓸 수 있는 게시판에는 글이 써지고 응답의 게시판이 맞다")
		void allowed(String who, String board) throws Exception {
			create(token(who), board, "제목", "본문")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andExpect(jsonPath("$.data.board").value(board))
					.andExpect(jsonPath("$.data.title").value("제목"))
					.andExpect(jsonPath("$.data.content").value("본문"))
					.andExpect(jsonPath("$.data.mine").value(true))
					.andExpect(jsonPath("$.data.hidden").value(false))
					.andExpect(jsonPath("$.data.edited").value(false))
					.andExpect(jsonPath("$.data.editedAt").value(nullValue()))
					.andExpect(jsonPath("$.data.createdAt", matchesPattern(TIME_PATTERN)));
			assertThat(postRepository.count()).isEqualTo(1);
		}

		@ParameterizedTest(name = "{0}가 {1} 게시판에 쓰면 404")
		@CsvSource({
				"patient1, GUARDIAN", "patient1, INFO",
				"guard1, PATIENT", "guard1, INFO",
				"other1, PATIENT", "other1, GUARDIAN", "other1, INFO"})
		@DisplayName("쓸 수 없는 게시판(정보 게시판의 일반 사용자 포함)에 쓰면 404 게시판 없음이고 저장되지 않는다 (Q3, Q4)")
		void denied(String who, String board) throws Exception {
			create(token(who), board, "제목", "본문")
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.data").value(nullValue()))
					.andExpect(jsonPath("$.message").value(MSG_BOARD_NOT_FOUND));
			assertThat(postRepository.count()).isZero();
		}
	}

	@Nested
	@DisplayName("읽을 수 없는 게시판의 글 (3.1, 6.3)")
	class UnreadableBoard {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"guard1", "other1"})
		@DisplayName("환자 게시판 글을 보호자·기타가 id로 조회·수정·삭제하면 모두 404이고 글은 그대로다")
		void patientBoard(String who) throws Exception {
			Long postId = createPost(patient1, "PATIENT");

			expectPostNotFound(getPost(token(who), postId));
			expectPostNotFound(update(token(who), postId, "바꾼 제목", "바꾼 본문"));
			expectPostNotFound(deletePost(token(who), postId));

			Map<String, Object> row = row(postId);
			assertThat(row.get("TITLE")).isEqualTo("제목");
			assertThat(row.get("EDITED_AT")).isNull();
			assertThat(row.get("DELETED_AT")).isNull();
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient1", "other1"})
		@DisplayName("보호자 게시판 글을 환자·기타가 id로 조회·수정·삭제하면 모두 404다")
		void guardianBoard(String who) throws Exception {
			Long postId = createPost(guardian1, "GUARDIAN");

			expectPostNotFound(getPost(token(who), postId));
			expectPostNotFound(update(token(who), postId, "바꾼 제목", "바꾼 본문"));
			expectPostNotFound(deletePost(token(who), postId));
			assertThat(row(postId).get("DELETED_AT")).isNull();
		}

		@Test
		@DisplayName("관리자는 환자·보호자 게시판의 글을 읽을 수 있다 (D1)")
		void adminReads() throws Exception {
			Long patientPost = createPost(patient1, "PATIENT");
			Long guardianPost = createPost(guardian1, "GUARDIAN");

			getPost(admin1, patientPost).andExpect(status().isOk()).andExpect(jsonPath("$.data.mine").value(false));
			getPost(admin1, guardianPost).andExpect(status().isOk()).andExpect(jsonPath("$.data.mine").value(false));
		}

		@Test
		@DisplayName("모두 읽는 게시판의 글은 다른 역할도 읽을 수 있다")
		void openBoards() throws Exception {
			Long freePost = createPost(patient1, "FREE");
			Long infoPost = createPost(admin1, "INFO");

			for (String reader : List.of(patient2, guardian1, other1)) {
				getPost(reader, freePost).andExpect(status().isOk());
				getPost(reader, infoPost).andExpect(status().isOk());
			}
		}

		@Test
		@DisplayName("없는 글 id는 조회·수정·삭제 모두 404다")
		void notExists() throws Exception {
			expectPostNotFound(getPost(patient1, 999_999L));
			expectPostNotFound(update(patient1, 999_999L, "제목", "본문"));
			expectPostNotFound(deletePost(patient1, 999_999L));
		}
	}

	@Nested
	@DisplayName("작성자 본인 확인 (3.2)")
	class NotAuthor {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient2", "admin1"})
		@DisplayName("작성자가 아닌 사람(관리자 포함)의 수정·삭제는 404이고 글은 그대로다")
		void denied(String who) throws Exception {
			Long postId = createPost(patient1, "PATIENT");

			expectPostNotFound(update(token(who), postId, "바꾼 제목", "바꾼 본문"));
			expectPostNotFound(deletePost(token(who), postId));

			Map<String, Object> row = row(postId);
			assertThat(row.get("TITLE")).isEqualTo("제목");
			assertThat(row.get("CONTENT")).isEqualTo("본문");
			assertThat(row.get("EDITED_AT")).isNull();
			assertThat(row.get("DELETED_AT")).isNull();
		}
	}

	@Nested
	@DisplayName("수정 (Q10, D7)")
	class Update {

		@Test
		@DisplayName("수정하면 제목·본문이 바뀌고 edited가 true, editedAt이 채워진다. 상세에서도 그대로다")
		void edit() throws Exception {
			Long postId = createPost(patient1, "FREE");

			update(patient1, postId, "바꾼 제목", "바꾼 본문")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.id").value(postId))
					.andExpect(jsonPath("$.data.title").value("바꾼 제목"))
					.andExpect(jsonPath("$.data.content").value("바꾼 본문"))
					.andExpect(jsonPath("$.data.edited").value(true))
					.andExpect(jsonPath("$.data.editedAt", matchesPattern(TIME_PATTERN)))
					.andExpect(jsonPath("$.data.mine").value(true));

			getPost(other1, postId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.title").value("바꾼 제목"))
					.andExpect(jsonPath("$.data.edited").value(true))
					.andExpect(jsonPath("$.data.editedAt", matchesPattern(TIME_PATTERN)));
		}

		@Test
		@DisplayName("요청 본문에 다른 board를 넣어도 게시판은 바뀌지 않는다")
		void boardUnchanged() throws Exception {
			Long postId = createPost(patient1, "PATIENT");

			raw(put(POSTS + "/" + postId), patient1, """
					{"board": "FREE", "title": "바꾼 제목", "content": "바꾼 본문"}
					""")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.board").value("PATIENT"));

			assertThat(row(postId).get("BOARD")).isEqualTo("PATIENT");
			expectPostNotFound(getPost(other1, postId));
		}

		@Test
		@DisplayName("수정해도 작성 시각은 바뀌지 않는다")
		void createdAtKept() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Object before = row(postId).get("CREATED_AT");

			update(patient1, postId, "바꾼 제목", "바꾼 본문").andExpect(status().isOk());

			assertThat(row(postId).get("CREATED_AT")).isEqualTo(before);
		}
	}

	@Nested
	@DisplayName("삭제 (Q11)")
	class Delete {

		@Test
		@DisplayName("삭제하면 deleted_at만 채워지고 행과 제목·본문은 남는다")
		void softDelete() throws Exception {
			Long postId = createPost(patient1, "FREE");

			deletePost(patient1, postId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andExpect(jsonPath("$.data").value(nullValue()));

			Map<String, Object> row = row(postId);
			assertThat(row.get("DELETED_AT")).isNotNull();
			assertThat(row.get("HIDDEN_AT")).isNull();
			assertThat(row.get("EDITED_AT")).isNull();
			assertThat(row.get("TITLE")).isEqualTo("제목");
			assertThat(row.get("CONTENT")).isEqualTo("본문");
			assertThat(postRepository.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("삭제한 글은 작성자·다른 사람·관리자 모두 조회·수정·삭제가 404다")
		void goneForEveryone() throws Exception {
			Long postId = createPost(patient1, "FREE");
			deletePost(patient1, postId).andExpect(status().isOk());
			Object deletedAt = row(postId).get("DELETED_AT");

			for (String who : List.of(patient1, patient2, admin1)) {
				expectPostNotFound(getPost(who, postId));
				expectPostNotFound(update(who, postId, "바꾼 제목", "바꾼 본문"));
				expectPostNotFound(deletePost(who, postId));
			}
			Map<String, Object> row = row(postId);
			assertThat(row.get("TITLE")).isEqualTo("제목");
			assertThat(row.get("DELETED_AT")).isEqualTo(deletedAt);
		}
	}

	@Nested
	@DisplayName("숨긴 글 (4.1, D8)")
	class Hidden {

		@Test
		@DisplayName("작성자에게는 hidden: true로 보인다")
		void authorSees() throws Exception {
			Long postId = hiddenPost(patient1, "FREE");

			getPost(patient1, postId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.hidden").value(true))
					.andExpect(jsonPath("$.data.mine").value(true))
					.andExpect(jsonPath("$.data.title").value("제목"));
		}

		@Test
		@DisplayName("작성자의 수정은 400이고 글은 그대로다")
		void authorCannotEdit() throws Exception {
			Long postId = hiddenPost(patient1, "FREE");

			update(patient1, postId, "바꾼 제목", "바꾼 본문")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.message").value(MSG_HIDDEN));

			Map<String, Object> row = row(postId);
			assertThat(row.get("TITLE")).isEqualTo("제목");
			assertThat(row.get("EDITED_AT")).isNull();
			assertThat(row.get("HIDDEN_AT")).isNotNull();
		}

		@Test
		@DisplayName("작성자는 삭제할 수 있고, 숨김 표시는 그대로 남는다")
		void authorCanDelete() throws Exception {
			Long postId = hiddenPost(patient1, "FREE");

			deletePost(patient1, postId).andExpect(status().isOk());

			Map<String, Object> row = row(postId);
			assertThat(row.get("DELETED_AT")).isNotNull();
			assertThat(row.get("HIDDEN_AT")).isNotNull();
			expectPostNotFound(getPost(patient1, postId));
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient2", "other1", "admin1"})
		@DisplayName("다른 사람(관리자 포함)에게는 조회·수정·삭제 모두 404다")
		void othersNotFound(String who) throws Exception {
			Long postId = hiddenPost(patient1, "FREE");

			expectPostNotFound(getPost(token(who), postId));
			expectPostNotFound(update(token(who), postId, "바꾼 제목", "바꾼 본문"));
			expectPostNotFound(deletePost(token(who), postId));
			assertThat(row(postId).get("DELETED_AT")).isNull();
		}
	}

	@Nested
	@DisplayName("제목·본문 검증 (Q9)")
	class Validation {

		@Test
		@DisplayName("앞뒤 공백을 지우고 저장한다. 가운데 공백은 남는다")
		void stripped() throws Exception {
			create(patient1, "FREE", "  제 목 \\t", "\\n 본  문 \\n ")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.title").value("제 목"))
					.andExpect(jsonPath("$.data.content").value("본  문"));
			Long postId = postRepository.findAll().getFirst().getId();
			assertThat(row(postId).get("TITLE")).isEqualTo("제 목");

			update(patient1, postId, " 바꾼 제목 ", " 바꾼 본문 ")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.title").value("바꾼 제목"))
					.andExpect(jsonPath("$.data.content").value("바꾼 본문"));
		}

		@Test
		@DisplayName("제목 100자·본문 5000자는 통과하고, 앞뒤 공백은 길이에 세지 않는다")
		void maxLength() throws Exception {
			create(patient1, "FREE", "가".repeat(100), "나".repeat(5000)).andExpect(status().isOk());
			create(patient1, "FREE", "  " + "가".repeat(100) + "  ", "  " + "나".repeat(5000) + "  ")
					.andExpect(status().isOk());
			Long postId = postRepository.findAll().getFirst().getId();
			update(patient1, postId, " " + "다".repeat(100) + " ", "라".repeat(5000)).andExpect(status().isOk());
			assertThat(row(postId).get("TITLE")).isEqualTo("다".repeat(100));
		}

		@Test
		@DisplayName("제목 101자, 본문 5001자는 400이다")
		void tooLong() throws Exception {
			create(patient1, "FREE", "가".repeat(101), "본문")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("제목은 100자 이하로 입력해주세요."));
			create(patient1, "FREE", "제목", "나".repeat(5001))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("내용은 5000자 이하로 입력해주세요."));
			assertThat(postRepository.count()).isZero();

			Long postId = createPost(patient1, "FREE");
			update(patient1, postId, "가".repeat(101), "본문").andExpect(status().isBadRequest());
			update(patient1, postId, "제목", "나".repeat(5001)).andExpect(status().isBadRequest());
			assertThat(row(postId).get("EDITED_AT")).isNull();
		}

		@ParameterizedTest(name = "[{0}]")
		@ValueSource(strings = {"", " ", "   ", "\\t \\n"})
		@DisplayName("빈 값이나 공백만 있는 제목·본문은 400이다")
		void blank(String value) throws Exception {
			create(patient1, "FREE", value, "본문")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("제목을 입력해주세요."));
			create(patient1, "FREE", "제목", value)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("내용을 입력해주세요."));
			assertThat(postRepository.count()).isZero();

			Long postId = createPost(patient1, "FREE");
			update(patient1, postId, value, "본문").andExpect(status().isBadRequest());
			update(patient1, postId, "제목", value).andExpect(status().isBadRequest());
			assertThat(row(postId).get("EDITED_AT")).isNull();
		}

		@ParameterizedTest(name = "[{0}]")
		@ValueSource(strings = {"\\u00a0", "\\u200b", "\\ufeff", "\\u3164", "\\u2800", "\\u3000", "\\u00a0\\u200b \\u3164\\t"})
		@DisplayName("보이지 않는 문자(NBSP·폭 없는 공백·BOM·한글 채움·점자 빈칸·전각 공백)로만 된 제목·본문은 400이다")
		void invisibleOnly(String value) throws Exception {
			create(patient1, "FREE", value, "본문")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("제목을 입력해주세요."));
			create(patient1, "FREE", "제목", value)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("내용을 입력해주세요."));
			assertThat(postRepository.count()).isZero();

			Long postId = createPost(patient1, "FREE");
			update(patient1, postId, value, "본문").andExpect(status().isBadRequest());
			update(patient1, postId, "제목", value).andExpect(status().isBadRequest());
			assertThat(row(postId).get("EDITED_AT")).isNull();
		}

		@Test
		@DisplayName("앞뒤의 보이지 않는 문자는 지우고, 가운데 것은 남긴다")
		void invisibleEdgesStripped() throws Exception {
			create(patient1, "FREE", "\\u00a0\\u200b제\\u00a0목\\u3164\\ufeff", "\\u2800본\\u200b문\\u00a0")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.title").value("제 목"))
					.andExpect(jsonPath("$.data.content").value("본​문"));
		}

		@Test
		@DisplayName("제목·본문·게시판이 빠지면 400이다")
		void missing() throws Exception {
			raw(post(POSTS), patient1, """
					{"board": "FREE", "content": "본문"}
					""").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("제목을 입력해주세요."));
			raw(post(POSTS), patient1, """
					{"board": "FREE", "title": "제목"}
					""").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("내용을 입력해주세요."));
			raw(post(POSTS), patient1, """
					{"title": "제목", "content": "본문"}
					""").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("게시판을 선택해주세요."));
			assertThat(postRepository.count()).isZero();
		}

		@Test
		@DisplayName("없는 게시판 값은 400이다")
		void unknownBoard() throws Exception {
			create(patient1, "NOTICE", "제목", "본문")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false));
			assertThat(postRepository.count()).isZero();
		}
	}

	@Nested
	@DisplayName("작성자 표시 (4.3, Q8)")
	class Author {

		@Test
		@DisplayName("author에는 닉네임·역할·관리자 여부만 있고, 응답 어디에도 ibdType과 사용자 id가 없다")
		void onlyPublicFields() throws Exception {
			Long postId = createPost(patient1, "FREE");

			String body = getPost(patient2, postId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.author.*", hasSize(3)))
					.andExpect(jsonPath("$.data.author.nickname").value("patient1"))
					.andExpect(jsonPath("$.data.author.role").value("PATIENT"))
					.andExpect(jsonPath("$.data.author.admin").value(false))
					.andExpect(jsonPath("$.data.mine").value(false))
					.andReturn().getResponse().getContentAsString();

			Map<String, Object> data = JsonPath.read(body, "$.data");
			assertThat(data.keySet()).containsExactlyInAnyOrder(
					"id", "board", "title", "content", "author", "mine", "hidden", "edited", "editedAt", "createdAt");
			Long authorId = userRepository.findByUsername("patient1").orElseThrow().getId();
			assertThat(body).doesNotContain("ibdType", "CROHNS_DISEASE", "userId", "authorId", "username");
			assertThat(JsonPath.<Map<String, Object>>read(body, "$.data.author").values())
					.doesNotContain(authorId.intValue(), authorId);
		}

		@Test
		@DisplayName("글쓰기·수정 응답의 author도 같은 세 필드만 있다")
		void sameOnWrite() throws Exception {
			create(patient1, "FREE", "제목", "본문")
					.andExpect(jsonPath("$.data.author.*", hasSize(3)))
					.andExpect(jsonPath("$.data.author.ibdType").doesNotExist());
			Long postId = postRepository.findAll().getFirst().getId();
			update(patient1, postId, "바꾼 제목", "본문")
					.andExpect(jsonPath("$.data.author.*", hasSize(3)))
					.andExpect(jsonPath("$.data.author.ibdType").doesNotExist());
		}

		@Test
		@DisplayName("관리자가 쓴 글은 admin: true이고 역할도 함께 온다. 보호자·기타의 역할이 맞게 나온다")
		void rolesAndAdmin() throws Exception {
			Long adminPost = createPost(admin1, "INFO");
			Long guardianPost = createPost(guardian1, "FREE");
			Long otherPost = createPost(other1, "FREE");

			getPost(patient1, adminPost)
					.andExpect(jsonPath("$.data.author.nickname").value("admin1"))
					.andExpect(jsonPath("$.data.author.role").value("PATIENT"))
					.andExpect(jsonPath("$.data.author.admin").value(true));
			getPost(patient1, guardianPost)
					.andExpect(jsonPath("$.data.author.role").value("GUARDIAN"))
					.andExpect(jsonPath("$.data.author.admin").value(false));
			getPost(patient1, otherPost)
					.andExpect(jsonPath("$.data.author.role").value("OTHER"))
					.andExpect(jsonPath("$.data.author.admin").value(false));
		}
	}

	@Nested
	@DisplayName("인증")
	class Auth {

		@Test
		@DisplayName("토큰이 없으면 모든 글 API가 401이다")
		void noToken() throws Exception {
			Long postId = createPost(patient1, "FREE");

			mockMvc.perform(post(POSTS).contentType(MediaType.APPLICATION_JSON)
							.content("{\"board\": \"FREE\", \"title\": \"제목\", \"content\": \"본문\"}"))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(get(POSTS + "/" + postId)).andExpect(status().isUnauthorized());
			mockMvc.perform(put(POSTS + "/" + postId).contentType(MediaType.APPLICATION_JSON)
							.content("{\"title\": \"제목\", \"content\": \"본문\"}"))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(delete(POSTS + "/" + postId)).andExpect(status().isUnauthorized());
			assertThat(row(postId).get("DELETED_AT")).isNull();
		}
	}

	@Nested
	@DisplayName("동시성 - 수정하는 사이에 커밋된 숨김·삭제가 풀리지 않는다 (6.1)")
	class Concurrent {

		@Test
		@DisplayName("다른 트랜잭션이 글을 잠그고 숨기는 동안 온 수정은 기다렸다가 400이 되고, 숨김은 남는다")
		void hideDuringEdit() throws Exception {
			Long postId = createPost(patient1, "FREE");

			int status = runWhileLocked(postId, "hidden_at", () -> update(patient1, postId, "바꾼 제목", "바꾼 본문"));

			assertThat(status).isEqualTo(400);
			Map<String, Object> row = row(postId);
			assertThat(row.get("HIDDEN_AT")).isNotNull();
			assertThat(row.get("TITLE")).isEqualTo("제목");
			assertThat(row.get("EDITED_AT")).isNull();
		}

		@Test
		@DisplayName("다른 트랜잭션이 글을 잠그고 삭제 표시를 하는 동안 온 수정은 기다렸다가 404가 되고, 삭제는 남는다")
		void deleteDuringEdit() throws Exception {
			Long postId = createPost(patient1, "FREE");

			int status = runWhileLocked(postId, "deleted_at", () -> update(patient1, postId, "바꾼 제목", "바꾼 본문"));

			assertThat(status).isEqualTo(404);
			Map<String, Object> row = row(postId);
			assertThat(row.get("DELETED_AT")).isNotNull();
			assertThat(row.get("TITLE")).isEqualTo("제목");
			assertThat(row.get("EDITED_AT")).isNull();
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("작성자의 수정과 삭제가 동시에 와도 삭제는 항상 남는다")
		void editAndDeleteRace() throws Exception {
			Long postId = createPost(patient1, "FREE");

			List<Integer> statuses = runConcurrently(List.of(
					() -> update(patient1, postId, "바꾼 제목", "바꾼 본문"),
					() -> deletePost(patient1, postId)));

			assertThat(statuses.get(1)).isEqualTo(200);
			assertThat(statuses.get(0)).isIn(200, 404);
			assertThat(row(postId).get("DELETED_AT")).isNotNull();
			expectPostNotFound(getPost(patient1, postId));
		}

		/**
		 * 다른 트랜잭션에서 글 행을 SELECT ... FOR UPDATE로 잠그고 column을 채운 채 커밋하지 않고 둔다.
		 * 그 사이 request를 보내고, request가 잠금을 기다리는 것을 H2 세션 목록(BLOCKER_ID)으로 확인한 뒤 커밋한다.
		 * request의 상태 코드를 돌려준다.
		 */
		private int runWhileLocked(Long postId, String column, Callable<ResultActions> request) throws Exception {
			ExecutorService pool = Executors.newFixedThreadPool(2);
			CountDownLatch locked = new CountDownLatch(1);
			CountDownLatch release = new CountDownLatch(1);
			try {
				Future<?> holder = pool.submit(() -> tx.executeWithoutResult(s -> {
					jdbc.queryForObject("select id from community_post where id = ? for update", Long.class, postId);
					jdbc.update("update community_post set " + column + " = ? where id = ?",
							Timestamp.valueOf(LocalDateTime.of(2026, 12, 16, 12, 0)), postId);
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

				Future<ResultActions> response = pool.submit(request);
				try {
					waitUntilSomeoneBlocked();
				} finally {
					release.countDown();
				}
				holder.get(30, TimeUnit.SECONDS);
				return response.get(30, TimeUnit.SECONDS).andReturn().getResponse().getStatus();
			} finally {
				release.countDown();
				pool.shutdownNow();
			}
		}

		/** 잠금을 기다리는 세션이 생길 때까지 기다린다. 5초 안에 생기지 않으면 실패한다. */
		private void waitUntilSomeoneBlocked() throws InterruptedException {
			long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
			while (System.nanoTime() < deadline) {
				Integer blocked = jdbc.queryForObject(
						"select count(*) from information_schema.sessions where blocker_id is not null", Integer.class);
				if (blocked != null && blocked > 0) {
					return;
				}
				Thread.sleep(5);
			}
			fail("요청이 잠금을 기다리지 않았다");
		}

		/** 요청을 한꺼번에 보내고 상태 코드를 요청 순서대로 모은다. */
		private List<Integer> runConcurrently(List<Callable<ResultActions>> requests) throws Exception {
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
				List<Integer> statuses = new ArrayList<>();
				for (Future<ResultActions> future : futures) {
					statuses.add(future.get(30, TimeUnit.SECONDS).andReturn().getResponse().getStatus());
				}
				return statuses;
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
			case "guard1" -> guardian1;
			case "other1" -> other1;
			case "admin1" -> admin1;
			default -> throw new IllegalArgumentException(who);
		};
	}

	private void expectPostNotFound(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.data").value(nullValue()))
				.andExpect(jsonPath("$.message").value(MSG_POST_NOT_FOUND))
				.andExpect(jsonPath("$.message", not(MSG_BOARD_NOT_FOUND)));
	}

	/** 글을 쓰고 id를 돌려준다. 제목은 "제목", 본문은 "본문"이다. */
	private Long createPost(String token, String board) throws Exception {
		String body = create(token, board, "제목", "본문")
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	/** 글을 쓰고 DB에서 hidden_at을 채운다 (숨김 API는 C07). */
	private Long hiddenPost(String token, String board) throws Exception {
		Long postId = createPost(token, board);
		jdbc.update("update community_post set hidden_at = ? where id = ?",
				Timestamp.valueOf(LocalDateTime.of(2026, 12, 16, 9, 0)), postId);
		return postId;
	}

	private Map<String, Object> row(Long postId) {
		return jdbc.queryForMap("select * from community_post where id = ?", postId);
	}

	/** title·content는 JSON 문자열 안에 그대로 들어간다. 따옴표는 쓰지 않고, \t·\n은 이스케이프한 채로 넘긴다. */
	private ResultActions create(String token, String board, String title, String content) throws Exception {
		return raw(post(POSTS), token, """
				{"board": "%s", "title": "%s", "content": "%s"}
				""".formatted(board, title, content));
	}

	private ResultActions getPost(String token, Long postId) throws Exception {
		return mockMvc.perform(get(POSTS + "/" + postId).header("Authorization", token));
	}

	private ResultActions update(String token, Long postId, String title, String content) throws Exception {
		return raw(put(POSTS + "/" + postId), token, """
				{"title": "%s", "content": "%s"}
				""".formatted(title, content));
	}

	private ResultActions deletePost(String token, Long postId) throws Exception {
		return mockMvc.perform(delete(POSTS + "/" + postId).header("Authorization", token));
	}

	private ResultActions raw(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
							  String token, String json) throws Exception {
		return mockMvc.perform(request.header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON).content(json));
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
