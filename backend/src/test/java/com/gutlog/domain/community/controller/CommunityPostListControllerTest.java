package com.gutlog.domain.community.controller;

import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.community.entity.CommunityComment;
import com.gutlog.domain.community.entity.CommunityPost;
import com.gutlog.domain.community.repository.CommunityCommentRepository;
import com.gutlog.domain.community.repository.CommunityPostRepository;
import com.gutlog.domain.community.repository.CommunityReportRepository;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 글 목록 API 통합 테스트 (C05, design.md 3.1, 4.1, 4.3, 5.2, 6.4, 6.5, D6, Q12).
 * 회원가입·로그인은 실제 API로 하고, 관리자는 회원가입으로 만들 수 없어 DB에서 권한을 바꾼다.
 * 글과 댓글은 개수가 많고 숨김·삭제 상태가 필요해서 리포지토리로 직접 저장한다. (숨김 API는 C07, 댓글 API는 C06)
 * 쿼리 수는 CommunityPostServiceQueryCountTest에서 확인한다.
 * 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CommunityPostListControllerTest {

	private static final String POSTS = "/api/community/posts";
	private static final String MSG_BOARD_NOT_FOUND = "게시판을 찾을 수 없습니다.";
	private static final String MSG_BAD_REQUEST = "잘못된 요청입니다.";
	private static final String MSG_SIZE = "한 번에 1~50개까지 조회할 수 있습니다.";
	private static final String MSG_PAGE = "페이지는 1 이상이어야 합니다.";
	private static final String TIME_PATTERN = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}";
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 9, 0);

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;
	@Autowired UserRepository userRepository;
	@Autowired CommunityPostRepository postRepository;
	@Autowired CommunityCommentRepository commentRepository;
	@Autowired CommunityReportRepository reportRepository;

	/** 환자 2명, 환자와 연결되지 않은 보호자, 기타, 관리자(역할은 환자) */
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
	@DisplayName("최신순 페이지 번호 (5.2, 6.4, Q12)")
	class Paging {

		@Test
		@DisplayName("45개를 20개씩 읽으면 1·2·3페이지가 20·20·5개로 최신순이고, 빠지거나 겹치는 글이 없다. 개수와 페이지 수가 맞다")
		void pagesInOrder() throws Exception {
			List<Long> ids = savePosts("patient1", BoardType.FREE, 45);

			Page first = list(patient1, "FREE", 1, 20);
			Page second = list(patient1, "FREE", 2, 20);
			Page third = list(patient1, "FREE", 3, 20);

			assertThat(first.ids()).hasSize(20);
			assertThat(second.ids()).hasSize(20);
			assertThat(third.ids()).hasSize(5);
			for (Page page : List.of(first, second, third)) {
				assertThat(page.totalCount()).isEqualTo(45);
				assertThat(page.totalPages()).isEqualTo(3);
				assertThat(page.size()).isEqualTo(20);
			}
			assertThat(List.of(first.page(), second.page(), third.page())).containsExactly(1, 2, 3);
			assertThat(concat(first, second, third)).containsExactlyElementsOf(descending(ids));
		}

		@Test
		@DisplayName("글 수가 size로 나누어떨어지면 totalPages가 딱 맞고, 그다음 페이지는 빈 목록이다")
		void exactMultiple() throws Exception {
			List<Long> ids = savePosts("patient1", BoardType.FREE, 40);

			Page first = list(patient1, "FREE", 1, 20);
			Page second = list(patient1, "FREE", 2, 20);
			Page third = list(patient1, "FREE", 3, 20);

			assertThat(first.totalPages()).isEqualTo(2);
			assertThat(second.ids()).hasSize(20);
			assertThat(third.ids()).isEmpty();
			assertThat(third.totalCount()).isEqualTo(40);
			assertThat(third.totalPages()).isEqualTo(2);
			assertThat(concat(first, second)).containsExactlyElementsOf(descending(ids));
		}

		@Test
		@DisplayName("page·size를 보내지 않으면 1페이지 20개다")
		void defaults() throws Exception {
			List<Long> ids = savePosts("patient1", BoardType.FREE, 21);

			mockMvc.perform(get(POSTS).param("board", "FREE").header("Authorization", patient1))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andExpect(jsonPath("$.data.posts", hasSize(20)))
					.andExpect(jsonPath("$.data.posts[0].id").value(descending(ids).getFirst()))
					.andExpect(jsonPath("$.data.page").value(1))
					.andExpect(jsonPath("$.data.size").value(20))
					.andExpect(jsonPath("$.data.totalCount").value(21))
					.andExpect(jsonPath("$.data.totalPages").value(2));
		}

		@Test
		@DisplayName("글이 없는 게시판은 빈 목록과 totalCount: 0, totalPages: 0이다")
		void emptyBoard() throws Exception {
			listRequest(patient1, "FREE", null, null)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.posts", empty()))
					.andExpect(jsonPath("$.data.page").value(1))
					.andExpect(jsonPath("$.data.totalCount").value(0))
					.andExpect(jsonPath("$.data.totalPages").value(0));
		}

		@ParameterizedTest(name = "page={0}")
		@ValueSource(ints = {2, 4, 1000, Integer.MAX_VALUE})
		@DisplayName("마지막 페이지보다 큰 page는 200 빈 목록이고 개수는 그대로다. 아주 큰 page도 500이 아니다")
		void beyondLastPage(int page) throws Exception {
			savePosts("patient1", BoardType.FREE, 3);

			listRequest(patient1, "FREE", page, 50)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.posts", empty()))
					.andExpect(jsonPath("$.data.page").value(page))
					.andExpect(jsonPath("$.data.totalCount").value(3))
					.andExpect(jsonPath("$.data.totalPages").value(1));
		}

		@Test
		@DisplayName("마지막 페이지가 꽉 차지 않아도 그 페이지의 글은 모두 나온다 (size 7, 글 15개 → 7·7·1)")
		void partialLastPage() throws Exception {
			List<Long> ids = savePosts("patient1", BoardType.FREE, 15);

			assertThat(readAll(patient1, "FREE", 7)).containsExactlyElementsOf(descending(ids));
			Page last = list(patient1, "FREE", 3, 7);
			assertThat(last.ids()).containsExactly(ids.getFirst());
			assertThat(last.totalPages()).isEqualTo(3);
		}

		@Test
		@DisplayName("다른 게시판의 글은 섞이지 않고 개수에도 들어가지 않는다")
		void otherBoardsExcluded() throws Exception {
			List<Long> free = new ArrayList<>();
			List<Long> question = new ArrayList<>();
			for (int i = 0; i < 6; i++) {
				free.add(savePost("patient1", BoardType.FREE, "자유" + i));
				question.add(savePost("patient1", BoardType.QUESTION, "질문" + i));
			}
			savePost("patient1", BoardType.PATIENT, "환자");

			Page freeFirst = list(patient1, "FREE", 1, 4);
			Page freeSecond = list(patient1, "FREE", 2, 4);
			Page questionAll = list(patient1, "QUESTION", 1, 50);

			assertThat(concat(freeFirst, freeSecond)).containsExactlyElementsOf(descending(free));
			assertThat(freeFirst.totalCount()).isEqualTo(6);
			assertThat(freeFirst.totalPages()).isEqualTo(2);
			assertThat(questionAll.ids()).containsExactlyElementsOf(descending(question));
			assertThat(questionAll.totalCount()).isEqualTo(6);
			listRequest(patient1, "FREE", 1, 50)
					.andExpect(jsonPath("$.data.posts[*].board", hasSize(6)))
					.andExpect(jsonPath("$.data.posts[?(@.board != 'FREE')]", empty()));
		}
	}

	@Nested
	@DisplayName("삭제·숨김 글 (4.1, 6.4)")
	class Visibility {

		@Test
		@DisplayName("삭제한 글은 작성자를 포함해 누구의 목록과 totalCount에도 없다")
		void deletedExcluded() throws Exception {
			Long kept = savePost("patient1", BoardType.FREE, "남은 글");
			saveDeletedPost("patient1", BoardType.FREE);

			for (String token : List.of(patient1, patient2, admin1)) {
				Page page = list(token, "FREE", 1, 20);
				assertThat(page.ids()).containsExactly(kept);
				assertThat(page.totalCount()).isEqualTo(1);
			}
		}

		@Test
		@DisplayName("숨긴 글은 작성자의 목록과 totalCount에만 hidden: true로 들어간다. 다른 사람(관리자 포함)에게는 없다")
		void hiddenOnlyForAuthor() throws Exception {
			Long visible = savePost("patient2", BoardType.FREE, "보이는 글");
			Long hidden = saveHiddenPost("patient1", BoardType.FREE);

			listRequest(patient1, "FREE", null, null)
					.andExpect(jsonPath("$.data.posts", hasSize(2)))
					.andExpect(jsonPath("$.data.totalCount").value(2))
					.andExpect(jsonPath("$.data.posts[0].id").value(hidden))
					.andExpect(jsonPath("$.data.posts[0].hidden").value(true))
					.andExpect(jsonPath("$.data.posts[0].mine").value(true))
					.andExpect(jsonPath("$.data.posts[1].id").value(visible))
					.andExpect(jsonPath("$.data.posts[1].hidden").value(false));
			for (String token : List.of(patient2, guardian1, other1, admin1)) {
				Page page = list(token, "FREE", 1, 20);
				assertThat(page.ids()).containsExactly(visible);
				assertThat(page.totalCount()).isEqualTo(1);
			}
		}

		@Test
		@DisplayName("숨긴·삭제한 글이 섞여 있어도 작성자와 다른 사람 모두 페이지를 끝까지 읽을 때 빠지거나 겹치지 않고, 개수가 사람마다 맞다")
		void pagingAcrossHidden() throws Exception {
			List<Long> authorSees = new ArrayList<>();
			List<Long> othersSee = new ArrayList<>();
			for (int i = 0; i < 30; i++) {
				if (i % 3 == 0) {
					authorSees.add(saveHiddenPost("patient1", BoardType.FREE));
				} else if (i % 7 == 0) {
					saveDeletedPost("patient1", BoardType.FREE);
				} else {
					Long id = savePost(i % 2 == 0 ? "patient1" : "patient2", BoardType.FREE, "글" + i);
					authorSees.add(id);
					othersSee.add(id);
				}
			}
			// patient2의 숨긴 글: patient2에게만 보이고 patient1에게는 남의 숨긴 글이다
			Long patient2Hidden = saveHiddenPost("patient2", BoardType.FREE);
			List<Long> patient2Sees = new ArrayList<>(othersSee);
			patient2Sees.add(patient2Hidden);

			assertThat(readAll(patient1, "FREE", 7)).containsExactlyElementsOf(descending(authorSees));
			assertThat(readAll(patient2, "FREE", 7)).containsExactlyElementsOf(descending(patient2Sees));
			assertThat(readAll(admin1, "FREE", 7)).containsExactlyElementsOf(descending(othersSee));
			assertThat(list(patient1, "FREE", 1, 7).totalCount()).isEqualTo(authorSees.size());
			assertThat(list(patient2, "FREE", 1, 7).totalCount()).isEqualTo(patient2Sees.size());
			assertThat(list(admin1, "FREE", 1, 7).totalCount()).isEqualTo(othersSee.size());
		}
	}

	@Nested
	@DisplayName("댓글 수 (D6, 6.5)")
	class CommentCount {

		@Test
		@DisplayName("보이는 댓글과 답글만 센다. 부모가 지워져도 보이는 답글은 센다")
		void countsVisibleOnly() throws Exception {
			CommunityPost target = findPost(savePost("patient1", BoardType.FREE, "댓글 많은 글"));
			User p1 = user("patient1");
			User p2 = user("patient2");

			CommunityComment normal = saveComment(CommunityComment.create(target, p1, "보통 1"));   // 셈
			saveComment(CommunityComment.create(target, p2, "보통 2"));                              // 셈
			saveComment(CommunityComment.reply(target, p2, normal, "보통 댓글의 답글"));               // 셈
			CommunityComment deletedParent = deleted(CommunityComment.create(target, p1, "삭제"));
			saveComment(deletedParent);                                                             // 안 셈
			saveComment(CommunityComment.reply(target, p2, deletedParent, "삭제된 댓글의 답글"));     // 셈
			CommunityComment hiddenParent = hidden(CommunityComment.create(target, p2, "숨김"));
			saveComment(hiddenParent);                                                              // 안 셈
			saveComment(CommunityComment.reply(target, p1, hiddenParent, "숨긴 댓글의 답글"));        // 셈
			saveComment(hidden(CommunityComment.reply(target, p1, normal, "숨긴 답글")));             // 안 셈
			saveComment(deleted(CommunityComment.reply(target, p1, normal, "삭제한 답글")));          // 안 셈

			Long empty = savePost("patient2", BoardType.FREE, "댓글 없는 글");
			CommunityPost other = findPost(savePost("patient2", BoardType.FREE, "다른 글"));
			saveComment(CommunityComment.create(other, p1, "다른 글 댓글"));

			for (String token : List.of(patient1, patient2, admin1)) {
				Map<Long, Integer> counts = commentCounts(token, "FREE");
				assertThat(counts).containsEntry(target.getId(), 5)
						.containsEntry(empty, 0)
						.containsEntry(other.getId(), 1);
			}
		}

		@Test
		@DisplayName("숨긴 댓글은 그 댓글의 작성자가 봐도 세지 않는다 (D6: 삭제·숨김이 아닌 것만)")
		void hiddenNotCountedForItsAuthor() throws Exception {
			CommunityPost target = findPost(savePost("patient2", BoardType.FREE, "글"));
			saveComment(hidden(CommunityComment.create(target, user("patient1"), "숨긴 내 댓글")));
			saveComment(CommunityComment.create(target, user("patient2"), "보통"));

			assertThat(commentCounts(patient1, "FREE")).containsEntry(target.getId(), 1);
		}

		@Test
		@DisplayName("여러 페이지에 걸쳐 각 글의 댓글 수가 맞다")
		void acrossPages() throws Exception {
			List<Long> ids = savePosts("patient1", BoardType.FREE, 6);
			for (int i = 0; i < ids.size(); i++) {
				CommunityPost p = findPost(ids.get(i));
				for (int c = 0; c < i; c++) {
					saveComment(CommunityComment.create(p, user("patient2"), "댓글" + c));
				}
			}

			String firstBody = listRequest(patient1, "FREE", 1, 4)
					.andExpect(status().isOk())
					.andReturn().getResponse().getContentAsString();
			String secondBody = listRequest(patient1, "FREE", 2, 4)
					.andExpect(status().isOk())
					.andReturn().getResponse().getContentAsString();

			List<Integer> counts = new ArrayList<>(JsonPath.<List<Integer>>read(firstBody, "$.data.posts[*].commentCount"));
			counts.addAll(JsonPath.<List<Integer>>read(secondBody, "$.data.posts[*].commentCount"));
			assertThat(counts).containsExactly(5, 4, 3, 2, 1, 0);
		}
	}

	@Nested
	@DisplayName("게시판 권한 (3.1, Q4, Q6)")
	class Permission {

		@ParameterizedTest(name = "{0}가 {1} 게시판 목록을 보면 404 게시판 없음")
		@CsvSource({
				"patient1, GUARDIAN",
				"guard1, PATIENT",
				"other1, PATIENT", "other1, GUARDIAN"})
		@DisplayName("읽을 수 없는 게시판의 목록은 404 CM001이다. 글이 있어도 내용이 새지 않는다")
		void unreadable(String who, String board) throws Exception {
			savePost("admin1", BoardType.valueOf(board), "비밀 글");

			listRequest(token(who), board, null, null)
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.data").value(nullValue()))
					.andExpect(jsonPath("$.message").value(MSG_BOARD_NOT_FOUND));
		}

		@ParameterizedTest(name = "{0}가 {1} 게시판 목록을 보면 200")
		@CsvSource({
				"patient1, FREE", "patient1, PATIENT", "patient1, INFO", "patient1, QUESTION",
				"guard1, FREE", "guard1, GUARDIAN", "guard1, INFO", "guard1, QUESTION",
				"other1, FREE", "other1, INFO", "other1, QUESTION",
				"admin1, FREE", "admin1, PATIENT", "admin1, GUARDIAN", "admin1, INFO", "admin1, QUESTION"})
		@DisplayName("읽을 수 있는 게시판의 목록은 그 게시판의 글을 준다. 글쓰기 권한이 없는 정보 게시판도 읽을 수 있다")
		void readable(String who, String board) throws Exception {
			Long id = savePost("admin1", BoardType.valueOf(board), "글");

			assertThat(list(token(who), board, null, 20).ids()).containsExactly(id);
		}

		@Test
		@DisplayName("환자와 연결되지 않은 보호자도 보호자 게시판 목록을 본다 (Q6)")
		void unlinkedGuardian() throws Exception {
			Integer links = jdbc.queryForObject("select count(*) from guardian_link", Integer.class);
			assertThat(links).isZero();
			Long id = savePost("guard1", BoardType.GUARDIAN, "보호자 글");

			assertThat(list(guardian1, "GUARDIAN", null, 20).ids()).containsExactly(id);
		}
	}

	@Nested
	@DisplayName("요청 값 검증")
	class Params {

		@ParameterizedTest(name = "board={0}")
		@ValueSource(strings = {"NOTICE", "free", "", "1"})
		@DisplayName("없는 board 값은 400이다")
		void unknownBoard(String board) throws Exception {
			listRequest(patient1, board, null, null)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
		}

		@Test
		@DisplayName("board를 보내지 않으면 400이다")
		void missingBoard() throws Exception {
			mockMvc.perform(get(POSTS).header("Authorization", patient1))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
		}

		@ParameterizedTest(name = "size={0}")
		@ValueSource(strings = {"0", "51", "-1", "1000"})
		@DisplayName("size가 1~50 밖이면 400과 범위 안내 문구다")
		void sizeOutOfRange(String size) throws Exception {
			mockMvc.perform(get(POSTS).param("board", "FREE").param("size", size).header("Authorization", patient1))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.data").value(nullValue()))
					.andExpect(jsonPath("$.message").value(MSG_SIZE));
		}

		@ParameterizedTest(name = "page={0}")
		@ValueSource(strings = {"0", "-1", "-2147483648"})
		@DisplayName("page가 1 미만이면 400과 안내 문구다")
		void pageBelowOne(String page) throws Exception {
			mockMvc.perform(get(POSTS).param("board", "FREE").param("page", page).header("Authorization", patient1))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.data").value(nullValue()))
					.andExpect(jsonPath("$.message").value(MSG_PAGE));
		}

		@ParameterizedTest(name = "{0}={1}")
		@CsvSource({"size, abc", "size, 1.5", "page, abc", "page, 1.5", "page, 99999999999"})
		@DisplayName("page·size가 정수가 아니거나 int 범위를 넘으면 400이다")
		void notNumber(String name, String value) throws Exception {
			mockMvc.perform(get(POSTS).param("board", "FREE").param(name, value).header("Authorization", patient1))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
		}

		@ParameterizedTest(name = "size={0}")
		@ValueSource(ints = {1, 50})
		@DisplayName("size 1과 50은 경계 안이라 그 개수만큼 준다")
		void sizeBoundary(int size) throws Exception {
			savePosts("patient1", BoardType.FREE, 51);

			Page page = list(patient1, "FREE", 1, size);

			assertThat(page.ids()).hasSize(size);
			assertThat(page.totalPages()).isEqualTo((51 + size - 1) / size);
		}
	}

	@Nested
	@DisplayName("응답 필드 (4.3, 5.2 PostSummary)")
	class Fields {

		@Test
		@DisplayName("한 줄에는 PostSummary 필드만 있고 본문·ibdType·사용자 id가 없다")
		void summaryFields() throws Exception {
			savePost("patient1", BoardType.FREE, "제목");

			String body = listRequest(patient2, "FREE", null, null)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.posts[0].title").value("제목"))
					.andExpect(jsonPath("$.data.posts[0].board").value("FREE"))
					.andExpect(jsonPath("$.data.posts[0].author.*", hasSize(3)))
					.andExpect(jsonPath("$.data.posts[0].author.nickname").value("patient1"))
					.andExpect(jsonPath("$.data.posts[0].author.role").value("PATIENT"))
					.andExpect(jsonPath("$.data.posts[0].author.admin").value(false))
					.andExpect(jsonPath("$.data.posts[0].mine").value(false))
					.andExpect(jsonPath("$.data.posts[0].hidden").value(false))
					.andExpect(jsonPath("$.data.posts[0].edited").value(false))
					.andExpect(jsonPath("$.data.posts[0].commentCount").value(0))
					.andExpect(jsonPath("$.data.posts[0].createdAt").value(matchesPattern(TIME_PATTERN)))
					.andReturn().getResponse().getContentAsString();

			Map<String, Object> data = JsonPath.read(body, "$.data");
			assertThat(data.keySet()).containsExactlyInAnyOrder("posts", "page", "size", "totalCount", "totalPages");
			Map<String, Object> row = JsonPath.read(body, "$.data.posts[0]");
			assertThat(row.keySet()).containsExactlyInAnyOrder(
					"id", "board", "title", "author", "mine", "hidden", "edited", "commentCount", "createdAt");
			Long authorId = userId("patient1");
			assertThat(body).doesNotContain("ibdType", "CROHNS_DISEASE", "content", "userId", "authorId", "username");
			assertThat(JsonPath.<Map<String, Object>>read(body, "$.data.posts[0].author").values())
					.doesNotContain(authorId.intValue(), authorId);
		}

		@Test
		@DisplayName("mine은 보는 사람 기준이고, 고친 글은 edited: true, 관리자가 쓴 글은 admin: true다")
		void mineEditedAdmin() throws Exception {
			Long mine = savePost("patient1", BoardType.FREE, "내 글");
			CommunityPost edited = CommunityPost.create(BoardType.FREE, user("patient2"), "고친 글", "본문");
			edited.edit("고친 글", "고친 본문", NOW);
			Long editedId = postRepository.save(edited).getId();
			Long byAdmin = savePost("admin1", BoardType.FREE, "관리자 글");
			Long byGuardian = savePost("guard1", BoardType.FREE, "보호자 글");

			listRequest(patient1, "FREE", null, null)
					.andExpect(jsonPath("$.data.posts[3].id").value(mine))
					.andExpect(jsonPath("$.data.posts[3].mine").value(true))
					.andExpect(jsonPath("$.data.posts[2].id").value(editedId))
					.andExpect(jsonPath("$.data.posts[2].mine").value(false))
					.andExpect(jsonPath("$.data.posts[2].edited").value(true))
					.andExpect(jsonPath("$.data.posts[1].id").value(byAdmin))
					.andExpect(jsonPath("$.data.posts[1].author.admin").value(true))
					.andExpect(jsonPath("$.data.posts[1].author.role").value("PATIENT"))
					.andExpect(jsonPath("$.data.posts[0].id").value(byGuardian))
					.andExpect(jsonPath("$.data.posts[0].author.role").value("GUARDIAN"))
					.andExpect(jsonPath("$.data.posts[0].author.admin").value(false));
			listRequest(patient2, "FREE", null, null)
					.andExpect(jsonPath("$.data.posts[2].mine").value(true))
					.andExpect(jsonPath("$.data.posts[3].mine").value(false));
		}
	}

	@Test
	@DisplayName("토큰이 없으면 401이다")
	void noToken() throws Exception {
		mockMvc.perform(get(POSTS).param("board", "FREE"))
				.andExpect(status().isUnauthorized());
	}

	// ---- 도우미 ----

	/** 한 페이지의 글 id(순서대로)와 페이지 정보 */
	private record Page(List<Long> ids, int page, int size, long totalCount, long totalPages) {
	}

	private Page list(String token, String board, Integer page, Integer size) throws Exception {
		String body = listRequest(token, board, page, size)
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		List<Number> ids = JsonPath.read(body, "$.data.posts[*].id");
		return new Page(
				ids.stream().map(Number::longValue).toList(),
				JsonPath.<Number>read(body, "$.data.page").intValue(),
				JsonPath.<Number>read(body, "$.data.size").intValue(),
				JsonPath.<Number>read(body, "$.data.totalCount").longValue(),
				JsonPath.<Number>read(body, "$.data.totalPages").longValue());
	}

	private ResultActions listRequest(String token, String board, Integer page, Integer size) throws Exception {
		MockHttpServletRequestBuilder request = get(POSTS).param("board", board).header("Authorization", token);
		if (page != null) {
			request.param("page", page.toString());
		}
		if (size != null) {
			request.param("size", size.toString());
		}
		return mockMvc.perform(request);
	}

	/**
	 * 1페이지부터 totalPages까지 읽은 글 id. 같은 글이 두 번 나오면 그대로 남겨 겹침을 잡는다.
	 * 모든 페이지의 totalPages가 같고, 마지막 페이지 다음은 빈 목록인지도 확인한다.
	 */
	private List<Long> readAll(String token, String board, int size) throws Exception {
		Page first = list(token, board, 1, size);
		List<Long> ids = new ArrayList<>(first.ids());
		for (int p = 2; p <= first.totalPages(); p++) {
			Page page = list(token, board, p, size);
			assertThat(page.totalPages()).isEqualTo(first.totalPages());
			ids.addAll(page.ids());
		}
		assertThat(list(token, board, (int) first.totalPages() + 1, size).ids()).isEmpty();
		return ids;
	}

	/** 글 id → commentCount (size 50으로 한 페이지에 다 읽는다) */
	private Map<Long, Integer> commentCounts(String token, String board) throws Exception {
		String body = listRequest(token, board, null, 50)
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		List<Number> ids = JsonPath.read(body, "$.data.posts[*].id");
		List<Integer> counts = JsonPath.read(body, "$.data.posts[*].commentCount");
		Map<Long, Integer> result = new java.util.HashMap<>();
		for (int i = 0; i < ids.size(); i++) {
			result.put(ids.get(i).longValue(), counts.get(i));
		}
		return result;
	}

	private static List<Long> concat(Page... pages) {
		List<Long> ids = new ArrayList<>();
		for (Page page : pages) {
			ids.addAll(page.ids());
		}
		return ids;
	}

	private static List<Long> descending(List<Long> ids) {
		return ids.stream().sorted(Comparator.reverseOrder()).toList();
	}

	/** 같은 작성자의 글을 count개 저장하고 id를 저장한 순서(오래된 순)로 돌려준다. */
	private List<Long> savePosts(String username, BoardType board, int count) {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			ids.add(savePost(username, board, "글" + i));
		}
		return ids;
	}

	private Long savePost(String username, BoardType board, String title) {
		return postRepository.save(CommunityPost.create(board, user(username), title, "본문")).getId();
	}

	private Long saveHiddenPost(String username, BoardType board) {
		CommunityPost post = CommunityPost.create(board, user(username), "숨긴 글", "본문");
		post.hide(NOW);
		return postRepository.save(post).getId();
	}

	private Long saveDeletedPost(String username, BoardType board) {
		CommunityPost post = CommunityPost.create(board, user(username), "지운 글", "본문");
		post.delete(NOW);
		return postRepository.save(post).getId();
	}

	private CommunityPost findPost(Long id) {
		return postRepository.findById(id).orElseThrow();
	}

	private CommunityComment saveComment(CommunityComment comment) {
		return commentRepository.save(comment);
	}

	private static CommunityComment hidden(CommunityComment comment) {
		comment.hide(NOW);
		return comment;
	}

	private static CommunityComment deleted(CommunityComment comment) {
		comment.delete(NOW);
		return comment;
	}

	private User user(String username) {
		return userRepository.findByUsername(username).orElseThrow();
	}

	private Long userId(String username) {
		return user(username).getId();
	}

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
