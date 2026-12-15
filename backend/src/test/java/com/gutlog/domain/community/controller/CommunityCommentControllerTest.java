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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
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
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 댓글·답글 목록·작성·수정·삭제 API 통합 테스트 (C06, design.md 3.1, 3.2, 4.1, 4.2, 4.3, 5.3, 6.1, 6.3, D3~D5, D8, Q13~Q15).
 * 회원가입·로그인·글쓰기는 실제 API로 하고, 관리자는 회원가입으로 만들 수 없어 DB에서 권한을 바꾼다.
 * 숨김 API는 C07에서 만들므로, 숨긴 글·댓글은 DB에서 hidden_at을 직접 채워 만든다.
 * 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CommunityCommentControllerTest {

	private static final String POSTS = "/api/community/posts";
	private static final String COMMENTS = "/api/community/comments";
	private static final String MSG_POST_NOT_FOUND = "게시글을 찾을 수 없습니다.";
	private static final String MSG_COMMENT_NOT_FOUND = "댓글을 찾을 수 없습니다.";
	private static final String MSG_REPLY_DEPTH = "답글에는 답글을 달 수 없습니다.";
	private static final String MSG_HIDDEN = "숨겨진 글이나 댓글에는 할 수 없는 작업입니다.";
	private static final String TIME_PATTERN = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}";
	private static final Timestamp SOME_TIME = Timestamp.valueOf(LocalDateTime.of(2026, 12, 16, 9, 0));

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
		jdbc.update("update community_comment set parent_id = null");
		commentRepository.deleteAllInBatch();
		postRepository.deleteAllInBatch();
		userRepository.deleteAllInBatch();
	}

	@Nested
	@DisplayName("답글 구조 (D4, Q13)")
	class Replies {

		@Test
		@DisplayName("최상위 댓글 하나에 여러 사람이 답글을 여러 개 달 수 있고, 목록에서 그 댓글의 replies에 모인다")
		void manyReplies() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");

			reply(patient2, postId, parentId, "답글1")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.content").value("답글1"))
					.andExpect(jsonPath("$.data.mine").value(true))
					.andExpect(jsonPath("$.data.replies", hasSize(0)));
			reply(guardian1, postId, parentId, "답글2").andExpect(status().isOk());
			reply(patient1, postId, parentId, "답글3").andExpect(status().isOk());
			reply(patient2, postId, parentId, "답글4").andExpect(status().isOk());

			list(patient1, postId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(parentId))
					.andExpect(jsonPath("$.data[0].replies", hasSize(4)))
					.andExpect(jsonPath("$.data[0].replies[*].content").value(
							contains("답글1", "답글2", "답글3", "답글4")))
					.andExpect(jsonPath("$.data[0].replies[0].replies", hasSize(0)))
					.andExpect(jsonPath("$.data[0].replies[3].replies", hasSize(0)));
			assertThat(jdbc.queryForObject(
					"select count(*) from community_comment where parent_id = ?", Integer.class, parentId)).isEqualTo(4);
		}

		@Test
		@DisplayName("답글에 답글을 달면 400 답글 깊이이고 저장되지 않는다")
		void replyToReply() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");
			Long replyId = replyId(patient2, postId, parentId, "답글");

			reply(patient1, postId, replyId, "답글의 답글")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.data").value(nullValue()))
					.andExpect(jsonPath("$.message").value(MSG_REPLY_DEPTH));
			assertThat(commentRepository.count()).isEqualTo(2);
		}

		@Test
		@DisplayName("내가 단 답글에 내가 답글을 달아도 400이다")
		void replyToOwnReply() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");
			Long replyId = replyId(patient2, postId, parentId, "답글");

			reply(patient2, postId, replyId, "답글의 답글")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_REPLY_DEPTH));
		}

		@Test
		@DisplayName("parentId 없이 쓴 댓글은 최상위 댓글이다")
		void topLevel() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "댓글");

			assertThat(commentRow(id).get("PARENT_ID")).isNull();
			list(patient1, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(id));
		}
	}

	@Nested
	@DisplayName("parentId가 보이지 않는 댓글이면 404 (5.3, 6.3)")
	class ParentNotFound {

		@Test
		@DisplayName("다른 글의 댓글 id를 parentId로 넣으면 404 댓글 없음이고 저장되지 않는다")
		void otherPostsComment() throws Exception {
			Long postA = createPost(patient1, "FREE");
			Long postB = createPost(patient1, "FREE");
			Long commentOfB = commentId(patient1, postB, "B의 댓글");

			expectCommentNotFound(reply(patient2, postA, commentOfB, "답글"));
			assertThat(commentRepository.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("다른 글(읽을 수 없는 게시판)의 댓글 id를 parentId로 넣어도 404 댓글 없음이다")
		void otherBoardsComment() throws Exception {
			Long freePost = createPost(patient1, "FREE");
			Long guardianPost = createPost(guardian1, "GUARDIAN");
			Long guardianComment = commentId(guardian1, guardianPost, "보호자 댓글");

			expectCommentNotFound(reply(patient1, freePost, guardianComment, "답글"));
		}

		@Test
		@DisplayName("없는 id를 parentId로 넣으면 404 댓글 없음이다")
		void notExists() throws Exception {
			Long postId = createPost(patient1, "FREE");

			expectCommentNotFound(reply(patient2, postId, 999_999L, "답글"));
			assertThat(commentRepository.count()).isZero();
		}

		@Test
		@DisplayName("지운 댓글(답글 없음)을 parentId로 넣으면 작성자 본인도 404다")
		void deletedParent() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");
			deleteComment(patient1, parentId).andExpect(status().isOk());

			expectCommentNotFound(reply(patient1, postId, parentId, "답글"));
			expectCommentNotFound(reply(patient2, postId, parentId, "답글"));
		}

		@Test
		@DisplayName("지워서 자리만 남은 댓글에는 답글을 달 수 없다 (404)")
		void placeholderParent() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");
			replyId(patient2, postId, parentId, "답글");
			deleteComment(patient1, parentId).andExpect(status().isOk());

			list(patient2, postId).andExpect(jsonPath("$.data[0].deleted").value(true));
			expectCommentNotFound(reply(patient2, postId, parentId, "답글2"));
			expectCommentNotFound(reply(patient1, postId, parentId, "답글2"));
			assertThat(commentRepository.count()).isEqualTo(2);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient2", "admin1"})
		@DisplayName("남의 숨긴 댓글(자리만 남은 것 포함)을 parentId로 넣으면 404다 (관리자 포함)")
		void othersHiddenParent(String who) throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long hiddenAlone = commentId(patient1, postId, "숨긴 댓글");
			Long hiddenWithReply = commentId(patient1, postId, "답글 있는 숨긴 댓글");
			replyId(guardian1, postId, hiddenWithReply, "답글");
			hideComment(hiddenAlone);
			hideComment(hiddenWithReply);

			expectCommentNotFound(reply(token(who), postId, hiddenAlone, "답글"));
			expectCommentNotFound(reply(token(who), postId, hiddenWithReply, "답글"));
			assertThat(commentRepository.count()).isEqualTo(3);
		}

		@Test
		@DisplayName("내 숨긴 댓글에 답글을 달면 400 숨김이다 (D8)")
		void ownHiddenParent() throws Exception {
			Long postId = createPost(patient2, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");
			hideComment(parentId);

			reply(patient1, postId, parentId, "답글")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_HIDDEN));
			assertThat(commentRepository.count()).isEqualTo(1);
		}
	}

	@Nested
	@DisplayName("목록 순서 (D5)")
	class Order {

		@Test
		@DisplayName("최상위 댓글과 답글이 각각 오래된 순이다. 답글은 섞여 달려도 자기 댓글 아래로 모인다")
		void oldestFirst() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long a = commentId(patient1, postId, "A");
			Long b = commentId(patient2, postId, "B");
			replyId(patient2, postId, a, "A-1");
			replyId(patient1, postId, b, "B-1");
			Long c = commentId(guardian1, postId, "C");
			replyId(guardian1, postId, a, "A-2");
			replyId(patient1, postId, c, "C-1");
			replyId(patient2, postId, b, "B-2");
			replyId(patient1, postId, a, "A-3");

			list(other1, postId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data[*].id").value(contains(
							a.intValue(), b.intValue(), c.intValue())))
					.andExpect(jsonPath("$.data[0].replies[*].content").value(
							contains("A-1", "A-2", "A-3")))
					.andExpect(jsonPath("$.data[1].replies[*].content").value(
							contains("B-1", "B-2")))
					.andExpect(jsonPath("$.data[2].replies[*].content").value(
							contains("C-1")));
		}

		@Test
		@DisplayName("댓글이 없는 글은 빈 배열이다")
		void empty() throws Exception {
			Long postId = createPost(patient1, "FREE");

			list(patient2, postId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("다른 글의 댓글은 섞이지 않는다")
		void onlyThisPost() throws Exception {
			Long postA = createPost(patient1, "FREE");
			Long postB = createPost(patient1, "FREE");
			commentId(patient1, postA, "A의 댓글");
			commentId(patient1, postB, "B의 댓글");

			list(patient1, postA)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].content").value("A의 댓글"));
		}
	}

	@Nested
	@DisplayName("삭제와 자리 표시 (4.2, Q14)")
	class DeletedPlaceholder {

		@Test
		@DisplayName("답글이 있는 댓글을 지우면 모두에게 content·author가 null인 자리만 남는다")
		void placeholder() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "지울 댓글");
			replyId(patient2, postId, parentId, "답글");
			updateComment(patient1, parentId, "고친 댓글").andExpect(status().isOk());

			deleteComment(patient1, parentId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andExpect(jsonPath("$.data").value(nullValue()));

			for (String viewer : List.of(patient1, patient2, admin1)) {
				list(viewer, postId)
						.andExpect(jsonPath("$.data", hasSize(1)))
						.andExpect(jsonPath("$.data[0].id").value(parentId))
						.andExpect(jsonPath("$.data[0].content").value(nullValue()))
						.andExpect(jsonPath("$.data[0].author").value(nullValue()))
						.andExpect(jsonPath("$.data[0].mine").value(false))
						.andExpect(jsonPath("$.data[0].deleted").value(true))
						.andExpect(jsonPath("$.data[0].hidden").value(false))
						.andExpect(jsonPath("$.data[0].edited").value(false))
						.andExpect(jsonPath("$.data[0].createdAt", matchesPattern(TIME_PATTERN)))
						.andExpect(jsonPath("$.data[0].replies", hasSize(1)))
						.andExpect(jsonPath("$.data[0].replies[0].content").value("답글"));
			}
			Map<String, Object> row = commentRow(parentId);
			assertThat(row.get("DELETED_AT")).isNotNull();
			assertThat(row.get("CONTENT")).isEqualTo("고친 댓글");
		}

		@Test
		@DisplayName("답글이 모두 사라지면 자리도 사라진다")
		void placeholderGoneWithReplies() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "지울 댓글");
			Long reply1 = replyId(patient2, postId, parentId, "답글1");
			Long reply2 = replyId(guardian1, postId, parentId, "답글2");
			deleteComment(patient1, parentId).andExpect(status().isOk());

			deleteComment(patient2, reply1).andExpect(status().isOk());
			list(other1, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].replies", hasSize(1)))
					.andExpect(jsonPath("$.data[0].replies[0].id").value(reply2));

			deleteComment(guardian1, reply2).andExpect(status().isOk());
			for (String viewer : List.of(patient1, patient2, guardian1, other1)) {
				list(viewer, postId).andExpect(jsonPath("$.data", hasSize(0)));
			}
		}

		@Test
		@DisplayName("답글이 남의 숨긴 답글뿐이면 그 사람에게는 자리도 답글도 안 보이고, 답글 작성자에게만 자리와 답글이 보인다")
		void placeholderOnlyForHiddenReplyAuthor() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "지울 댓글");
			Long replyId = replyId(patient2, postId, parentId, "숨긴 답글");
			hideComment(replyId);
			deleteComment(patient1, parentId).andExpect(status().isOk());

			list(patient1, postId).andExpect(jsonPath("$.data", hasSize(0)));
			list(admin1, postId).andExpect(jsonPath("$.data", hasSize(0)));
			list(patient2, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].deleted").value(true))
					.andExpect(jsonPath("$.data[0].content").value(nullValue()))
					.andExpect(jsonPath("$.data[0].replies", hasSize(1)))
					.andExpect(jsonPath("$.data[0].replies[0].hidden").value(true))
					.andExpect(jsonPath("$.data[0].replies[0].content").value("숨긴 답글"));
		}

		@Test
		@DisplayName("답글이 없는 댓글을 지우면 바로 목록에서 빠진다")
		void noReplies() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long keep = commentId(patient2, postId, "남길 댓글");
			Long removed = commentId(patient1, postId, "지울 댓글");

			deleteComment(patient1, removed).andExpect(status().isOk());

			list(patient1, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(keep));
		}

		@Test
		@DisplayName("지운 답글은 빠지고 부모 댓글은 그대로 보인다")
		void deletedReply() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");
			Long replyId = replyId(patient2, postId, parentId, "답글");

			deleteComment(patient2, replyId).andExpect(status().isOk());

			list(patient2, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].content").value("댓글"))
					.andExpect(jsonPath("$.data[0].deleted").value(false))
					.andExpect(jsonPath("$.data[0].replies", hasSize(0)));
			assertThat(commentRow(replyId).get("DELETED_AT")).isNotNull();
		}

		@Test
		@DisplayName("지운 댓글은 작성자도 다시 고치거나 지울 수 없다 (404)")
		void deletedCannotBeTouched() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient1, postId, "댓글");
			deleteComment(patient1, id).andExpect(status().isOk());
			Object deletedAt = commentRow(id).get("DELETED_AT");

			expectCommentNotFound(updateComment(patient1, id, "고친 댓글"));
			expectCommentNotFound(deleteComment(patient1, id));
			Map<String, Object> row = commentRow(id);
			assertThat(row.get("CONTENT")).isEqualTo("댓글");
			assertThat(row.get("DELETED_AT")).isEqualTo(deletedAt);
		}
	}

	@Nested
	@DisplayName("숨긴 댓글 (4.2, D8)")
	class HiddenComment {

		@Test
		@DisplayName("숨긴 최상위 댓글은 작성자에게만 hidden: true와 내용이 보이고, 답글이 없으면 다른 사람(관리자 포함)에게서 빠진다")
		void hiddenAlone() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "숨긴 댓글");
			hideComment(id);

			list(patient2, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(id))
					.andExpect(jsonPath("$.data[0].hidden").value(true))
					.andExpect(jsonPath("$.data[0].deleted").value(false))
					.andExpect(jsonPath("$.data[0].mine").value(true))
					.andExpect(jsonPath("$.data[0].content").value("숨긴 댓글"))
					.andExpect(jsonPath("$.data[0].author.nickname").value("patient2"));
			for (String viewer : List.of(patient1, guardian1, admin1)) {
				list(viewer, postId).andExpect(jsonPath("$.data", hasSize(0)));
			}
		}

		@Test
		@DisplayName("숨긴 최상위 댓글에 보이는 답글이 있으면 다른 사람에게는 자리만 남고, 작성자에게는 내용이 보인다")
		void hiddenWithReplies() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "숨긴 댓글");
			replyId(patient1, postId, id, "답글");
			hideComment(id);

			for (String viewer : List.of(patient1, admin1)) {
				list(viewer, postId)
						.andExpect(jsonPath("$.data", hasSize(1)))
						.andExpect(jsonPath("$.data[0].id").value(id))
						.andExpect(jsonPath("$.data[0].hidden").value(true))
						.andExpect(jsonPath("$.data[0].deleted").value(false))
						.andExpect(jsonPath("$.data[0].content").value(nullValue()))
						.andExpect(jsonPath("$.data[0].author").value(nullValue()))
						.andExpect(jsonPath("$.data[0].mine").value(false))
						.andExpect(jsonPath("$.data[0].replies", hasSize(1)))
						.andExpect(jsonPath("$.data[0].replies[0].content").value("답글"));
			}
			list(patient2, postId)
					.andExpect(jsonPath("$.data[0].content").value("숨긴 댓글"))
					.andExpect(jsonPath("$.data[0].hidden").value(true))
					.andExpect(jsonPath("$.data[0].mine").value(true))
					.andExpect(jsonPath("$.data[0].replies", hasSize(1)));
		}

		@Test
		@DisplayName("숨긴 답글은 작성자에게만 hidden: true로 보이고 다른 사람에게서는 빠진다")
		void hiddenReply() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");
			Long hidden = replyId(patient2, postId, parentId, "숨긴 답글");
			Long visible = replyId(guardian1, postId, parentId, "보이는 답글");
			hideComment(hidden);

			list(patient2, postId)
					.andExpect(jsonPath("$.data[0].replies", hasSize(2)))
					.andExpect(jsonPath("$.data[0].replies[0].id").value(hidden))
					.andExpect(jsonPath("$.data[0].replies[0].hidden").value(true))
					.andExpect(jsonPath("$.data[0].replies[0].content").value("숨긴 답글"))
					.andExpect(jsonPath("$.data[0].replies[1].hidden").value(false));
			for (String viewer : List.of(patient1, guardian1, admin1)) {
				list(viewer, postId)
						.andExpect(jsonPath("$.data[0].content").value("댓글"))
						.andExpect(jsonPath("$.data[0].replies", hasSize(1)))
						.andExpect(jsonPath("$.data[0].replies[0].id").value(visible));
			}
		}

		@Test
		@DisplayName("숨긴 댓글 밑의 답글이 모두 남의 숨긴 답글이면 다른 사람에게는 자리도 남지 않는다")
		void hiddenWithOnlyHiddenReplies() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient2, postId, "숨긴 댓글");
			Long replyId = replyId(guardian1, postId, parentId, "숨긴 답글");
			hideComment(parentId);
			hideComment(replyId);

			list(patient1, postId).andExpect(jsonPath("$.data", hasSize(0)));
			list(guardian1, postId)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].content").value(nullValue()))
					.andExpect(jsonPath("$.data[0].hidden").value(true))
					.andExpect(jsonPath("$.data[0].replies[0].content").value("숨긴 답글"));
		}

		@Test
		@DisplayName("숨긴 내 댓글은 고칠 수 없고(400) 내용이 그대로다")
		void authorCannotEdit() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "숨긴 댓글");
			hideComment(id);

			updateComment(patient2, id, "고친 댓글")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_HIDDEN));
			Map<String, Object> row = commentRow(id);
			assertThat(row.get("CONTENT")).isEqualTo("숨긴 댓글");
			assertThat(row.get("EDITED_AT")).isNull();
			assertThat(row.get("HIDDEN_AT")).isNotNull();
		}

		@Test
		@DisplayName("숨긴 내 댓글은 지울 수 있고, 숨김 표시도 남는다")
		void authorCanDelete() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "숨긴 댓글");
			hideComment(id);

			deleteComment(patient2, id).andExpect(status().isOk());

			Map<String, Object> row = commentRow(id);
			assertThat(row.get("DELETED_AT")).isNotNull();
			assertThat(row.get("HIDDEN_AT")).isNotNull();
			list(patient2, postId).andExpect(jsonPath("$.data", hasSize(0)));
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient1", "admin1"})
		@DisplayName("남의 숨긴 댓글을 고치거나 지우면 404다 (관리자 포함)")
		void othersNotFound(String who) throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "숨긴 댓글");
			hideComment(id);

			expectCommentNotFound(updateComment(token(who), id, "고친 댓글"));
			expectCommentNotFound(deleteComment(token(who), id));
			assertThat(commentRow(id).get("DELETED_AT")).isNull();
		}
	}

	@Nested
	@DisplayName("숨긴 글·삭제한 글의 댓글 (4.1, D8)")
	class HiddenOrDeletedPost {

		@Test
		@DisplayName("숨긴 글에는 작성자도 댓글·답글을 달 수 없다 (400)")
		void hiddenPostAuthor() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");
			hidePost(postId);

			comment(patient1, postId, "댓글2")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_HIDDEN));
			reply(patient1, postId, parentId, "답글")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_HIDDEN));
			assertThat(commentRepository.count()).isEqualTo(1);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient2", "guard1", "admin1"})
		@DisplayName("숨긴 글에 다른 사람(관리자 포함)이 댓글·답글을 달거나 목록을 보면 404 게시글 없음이다")
		void hiddenPostOthers(String who) throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");
			hidePost(postId);

			expectPostNotFound(comment(token(who), postId, "댓글2"));
			expectPostNotFound(reply(token(who), postId, parentId, "답글"));
			expectPostNotFound(list(token(who), postId));
			assertThat(commentRepository.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("숨긴 글의 작성자는 그 글의 댓글 목록을 볼 수 있다")
		void hiddenPostAuthorSeesComments() throws Exception {
			Long postId = createPost(patient1, "FREE");
			commentId(patient2, postId, "댓글");
			hidePost(postId);

			list(patient1, postId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].content").value("댓글"));
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient1", "patient2", "admin1"})
		@DisplayName("삭제한 글에는 작성자를 포함해 누구도 댓글·답글을 달거나 목록을 볼 수 없다 (404 게시글 없음)")
		void deletedPost(String who) throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient2, postId, "댓글");
			mockMvc.perform(delete(POSTS + "/" + postId).header("Authorization", patient1))
					.andExpect(status().isOk());

			expectPostNotFound(comment(token(who), postId, "댓글2"));
			expectPostNotFound(reply(token(who), postId, parentId, "답글"));
			expectPostNotFound(list(token(who), postId));
			assertThat(commentRepository.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("숨긴 내 글에 단 내 댓글은 고칠 수 없고(400) 지울 수 있다")
		void ownCommentOnOwnHiddenPost() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long a = commentId(patient1, postId, "댓글A");
			Long b = commentId(patient1, postId, "댓글B");
			hidePost(postId);

			updateComment(patient1, a, "고친 댓글")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_HIDDEN));
			assertThat(commentRow(a).get("CONTENT")).isEqualTo("댓글A");
			deleteComment(patient1, b).andExpect(status().isOk());
			assertThat(commentRow(b).get("DELETED_AT")).isNotNull();
		}

		@Test
		@DisplayName("글이 숨겨지면 다른 사람이 그 글에 단 자기 댓글도 고치거나 지울 수 없다 (404 댓글 없음)")
		void ownCommentOnOthersHiddenPost() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "댓글");
			hidePost(postId);

			expectCommentNotFound(updateComment(patient2, id, "고친 댓글"));
			expectCommentNotFound(deleteComment(patient2, id));
			Map<String, Object> row = commentRow(id);
			assertThat(row.get("CONTENT")).isEqualTo("댓글");
			assertThat(row.get("DELETED_AT")).isNull();
		}

		@ParameterizedTest(name = "{0}의 댓글")
		@ValueSource(strings = {"patient1", "patient2"})
		@DisplayName("삭제한 글에 달린 댓글은 그 댓글 작성자도 고치거나 지울 수 없다 (404 댓글 없음)")
		void commentOnDeletedPost(String who) throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(token(who), postId, "댓글");
			mockMvc.perform(delete(POSTS + "/" + postId).header("Authorization", patient1))
					.andExpect(status().isOk());

			expectCommentNotFound(updateComment(token(who), id, "고친 댓글"));
			expectCommentNotFound(deleteComment(token(who), id));
			Map<String, Object> row = commentRow(id);
			assertThat(row.get("CONTENT")).isEqualTo("댓글");
			assertThat(row.get("DELETED_AT")).isNull();
		}

		@Test
		@DisplayName("없는 글에 댓글을 달거나 목록을 보면 404 게시글 없음이다")
		void postNotExists() throws Exception {
			expectPostNotFound(comment(patient1, 999_999L, "댓글"));
			expectPostNotFound(list(patient1, 999_999L));
		}
	}

	@Nested
	@DisplayName("게시판 권한 (3.1, Q3, Q15)")
	class BoardPermission {

		@ParameterizedTest(name = "{0}가 {1} 게시판 글에 댓글")
		@CsvSource({
				"patient1, FREE", "patient1, PATIENT", "patient1, INFO", "patient1, QUESTION",
				"guard1, FREE", "guard1, GUARDIAN", "guard1, INFO", "guard1, QUESTION",
				"other1, FREE", "other1, INFO", "other1, QUESTION",
				"admin1, FREE", "admin1, PATIENT", "admin1, GUARDIAN", "admin1, INFO", "admin1, QUESTION"})
		@DisplayName("읽을 수 있는 게시판의 글에는 댓글·답글을 달고 목록을 볼 수 있다")
		void allowed(String who, String board) throws Exception {
			Long postId = createPost(admin1, board);

			Long parentId = commentId(token(who), postId, "댓글");
			replyId(token(who), postId, parentId, "답글");
			list(token(who), postId)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].replies", hasSize(1)));
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient1", "guard1", "other1"})
		@DisplayName("정보 게시판 글에 일반 사용자가 댓글을 달 수 있다 (Q3)")
		void infoBoard(String who) throws Exception {
			Long postId = createPost(admin1, "INFO");

			comment(token(who), postId, "감사합니다")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.content").value("감사합니다"))
					.andExpect(jsonPath("$.data.mine").value(true));
		}

		@ParameterizedTest(name = "{0}가 {1} 게시판 글의 댓글")
		@CsvSource({
				"patient1, GUARDIAN", "patient2, GUARDIAN", "other1, GUARDIAN",
				"guard1, PATIENT", "other1, PATIENT"})
		@DisplayName("읽을 수 없는 게시판 글의 댓글은 목록·작성·답글·수정·삭제가 모두 404다")
		void deniedAll(String who, String board) throws Exception {
			String writer = board.equals("PATIENT") ? patient1 : guardian1;
			Long postId = createPost(writer, board);
			Long parentId = commentId(writer, postId, "댓글");

			expectPostNotFound(list(token(who), postId));
			expectPostNotFound(comment(token(who), postId, "댓글2"));
			expectPostNotFound(reply(token(who), postId, parentId, "답글"));
			expectCommentNotFound(updateComment(token(who), parentId, "고친 댓글"));
			expectCommentNotFound(deleteComment(token(who), parentId));
			assertThat(commentRepository.count()).isEqualTo(1);
			assertThat(commentRow(parentId).get("CONTENT")).isEqualTo("댓글");
			assertThat(commentRow(parentId).get("DELETED_AT")).isNull();
		}

		@Test
		@DisplayName("관리자가 보호자 게시판에 댓글을 단 뒤 일반 사용자(환자)가 되면 자기 댓글도 목록·작성·수정·삭제가 모두 404다 (D2, DB 기준)")
		void demotedAdmin() throws Exception {
			Long postId = createPost(guardian1, "GUARDIAN");
			Long id = commentId(admin1, postId, "관리자 댓글");
			jdbc.update("update users set authority = 'USER' where username = ?", "admin1");

			expectPostNotFound(list(admin1, postId));
			expectPostNotFound(comment(admin1, postId, "댓글2"));
			expectCommentNotFound(updateComment(admin1, id, "고친 댓글"));
			expectCommentNotFound(deleteComment(admin1, id));
			Map<String, Object> row = commentRow(id);
			assertThat(row.get("CONTENT")).isEqualTo("관리자 댓글");
			assertThat(row.get("DELETED_AT")).isNull();
		}
	}

	@Nested
	@DisplayName("작성자 본인 확인 (3.2)")
	class NotAuthor {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"patient2", "guard1", "admin1"})
		@DisplayName("작성자가 아닌 사람(관리자, 글 작성자 포함)이 댓글·답글을 고치거나 지우면 404 댓글 없음이다")
		void denied(String who) throws Exception {
			Long postId = createPost(patient2, "FREE");
			Long commentId = commentId(patient1, postId, "댓글");
			Long replyId = replyId(patient1, postId, commentId, "답글");

			for (Long id : List.of(commentId, replyId)) {
				expectCommentNotFound(updateComment(token(who), id, "고친 댓글"));
				expectCommentNotFound(deleteComment(token(who), id));
				Map<String, Object> row = commentRow(id);
				assertThat(row.get("EDITED_AT")).isNull();
				assertThat(row.get("DELETED_AT")).isNull();
			}
		}

		@Test
		@DisplayName("없는 댓글을 고치거나 지우면 404 댓글 없음이다")
		void notExists() throws Exception {
			expectCommentNotFound(updateComment(patient1, 999_999L, "고친 댓글"));
			expectCommentNotFound(deleteComment(patient1, 999_999L));
		}
	}

	@Nested
	@DisplayName("수정 (5.3, D7)")
	class Update {

		@Test
		@DisplayName("내용이 바뀌고 edited가 true가 되며 작성 시각은 그대로다")
		void edit() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "댓글");
			Object createdAt = commentRow(id).get("CREATED_AT");

			updateComment(patient2, id, "고친 댓글")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.id").value(id))
					.andExpect(jsonPath("$.data.content").value("고친 댓글"))
					.andExpect(jsonPath("$.data.edited").value(true))
					.andExpect(jsonPath("$.data.mine").value(true))
					.andExpect(jsonPath("$.data.hidden").value(false))
					.andExpect(jsonPath("$.data.deleted").value(false))
					.andExpect(jsonPath("$.data.createdAt", matchesPattern(TIME_PATTERN)));

			Map<String, Object> row = commentRow(id);
			assertThat(row.get("EDITED_AT")).isNotNull();
			assertThat(row.get("CREATED_AT")).isEqualTo(createdAt);
			list(patient1, postId)
					.andExpect(jsonPath("$.data[0].content").value("고친 댓글"))
					.andExpect(jsonPath("$.data[0].edited").value(true));
		}

		@Test
		@DisplayName("최상위 댓글을 고친 응답의 replies에는 고친 사람에게 보이는 답글이 오래된 순으로 담긴다")
		void topLevelResponseHasReplies() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient1, postId, "댓글");
			replyId(patient2, postId, id, "답글1");
			Long hiddenOthers = replyId(guardian1, postId, id, "남의 숨긴 답글");
			Long hiddenMine = replyId(patient1, postId, id, "내 숨긴 답글");
			Long deleted = replyId(patient2, postId, id, "지운 답글");
			replyId(patient2, postId, id, "답글2");
			hideComment(hiddenOthers);
			hideComment(hiddenMine);
			deleteComment(patient2, deleted).andExpect(status().isOk());

			updateComment(patient1, id, "고친 댓글")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.replies[*].content").value(
							contains("답글1", "내 숨긴 답글", "답글2")))
					.andExpect(jsonPath("$.data.replies[1].hidden").value(true));
		}

		@Test
		@DisplayName("답글을 고친 응답의 replies는 빈 배열이다")
		void replyResponse() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long parentId = commentId(patient1, postId, "댓글");
			Long replyId = replyId(patient2, postId, parentId, "답글");

			updateComment(patient2, replyId, "고친 답글")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.content").value("고친 답글"))
					.andExpect(jsonPath("$.data.replies", hasSize(0)));
			assertThat(commentRow(replyId).get("PARENT_ID")).isEqualTo(parentId);
		}
	}

	@Nested
	@DisplayName("입력 검증 (D3)")
	class Validation {

		@Test
		@DisplayName("앞뒤 공백을 지우고 저장한다")
		void stripped() throws Exception {
			Long postId = createPost(patient1, "FREE");

			String body = comment(patient1, postId, "  댓글  ")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.content").value("댓글"))
					.andReturn().getResponse().getContentAsString();
			Long id = ((Number) JsonPath.read(body, "$.data.id")).longValue();
			updateComment(patient1, id, "\\n 고친 댓글 \\t")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.content").value("고친 댓글"));
			assertThat(commentRow(id).get("CONTENT")).isEqualTo("고친 댓글");
		}

		@Test
		@DisplayName("1000자는 작성·수정 모두 된다")
		void maxLength() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient1, postId, "가".repeat(1000));

			updateComment(patient1, id, "나".repeat(1000)).andExpect(status().isOk());
		}

		@Test
		@DisplayName("1001자는 작성·수정 모두 400이다")
		void tooLong() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient1, postId, "댓글");

			comment(patient1, postId, "가".repeat(1001))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("댓글은 1000자 이하로 입력해주세요."));
			updateComment(patient1, id, "가".repeat(1001))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("댓글은 1000자 이하로 입력해주세요."));
			assertThat(commentRepository.count()).isEqualTo(1);
			assertThat(commentRow(id).get("CONTENT")).isEqualTo("댓글");
		}

		@ParameterizedTest(name = "[{0}]")
		@ValueSource(strings = {"", "   ", "\\t\\n", "\\u00a0", "\\u200b", "\\u3164", "\\ufeff \\u2800"})
		@DisplayName("공백이나 보이지 않는 문자만 있으면 작성·답글·수정 모두 400이다")
		void blank(String value) throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient1, postId, "댓글");

			comment(patient1, postId, value)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("댓글을 입력해주세요."));
			reply(patient2, postId, id, value)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("댓글을 입력해주세요."));
			updateComment(patient1, id, value)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("댓글을 입력해주세요."));
			assertThat(commentRepository.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("content가 없으면 400이다")
		void missing() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient1, postId, "댓글");

			raw(post(POSTS + "/" + postId + "/comments"), patient1, "{}")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("댓글을 입력해주세요."));
			raw(put(COMMENTS + "/" + id), patient1, "{}")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("댓글을 입력해주세요."));
		}

		@Test
		@DisplayName("parentId가 숫자가 아니면 400이다")
		void parentIdNotNumber() throws Exception {
			Long postId = createPost(patient1, "FREE");

			raw(post(POSTS + "/" + postId + "/comments"), patient1, """
					{"content": "답글", "parentId": "abc"}
					""")
					.andExpect(status().isBadRequest());
			assertThat(commentRepository.count()).isZero();
		}
	}

	@Nested
	@DisplayName("작성자 표시 (4.3)")
	class Author {

		@Test
		@DisplayName("작성 응답과 목록의 author에는 닉네임·역할·관리자 여부만 있고 질환 종류와 사용자 id는 없다")
		void onlyPublicFields() throws Exception {
			Long postId = createPost(patient1, "FREE");

			comment(patient2, postId, "댓글")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.author.nickname").value("patient2"))
					.andExpect(jsonPath("$.data.author.role").value("PATIENT"))
					.andExpect(jsonPath("$.data.author.admin").value(false))
					.andExpect(jsonPath("$.data.author.ibdType").doesNotExist())
					.andExpect(jsonPath("$.data.author.id").doesNotExist())
					.andExpect(jsonPath("$.data.authorId").doesNotExist())
					.andExpect(jsonPath("$.data.postId").doesNotExist())
					.andExpect(jsonPath("$.data.deleted").value(false))
					.andExpect(jsonPath("$.data.hidden").value(false))
					.andExpect(jsonPath("$.data.edited").value(false))
					.andExpect(jsonPath("$.data.createdAt", matchesPattern(TIME_PATTERN)));

			list(patient1, postId)
					.andExpect(jsonPath("$.data[0].author.nickname").value("patient2"))
					.andExpect(jsonPath("$.data[0].author.ibdType").doesNotExist())
					.andExpect(jsonPath("$.data[0].author.id").doesNotExist())
					.andExpect(jsonPath("$.data[0].mine").value(false));
			list(patient2, postId).andExpect(jsonPath("$.data[0].mine").value(true));
		}

		@Test
		@DisplayName("역할 배지와 관리자 표시가 작성자마다 맞게 나온다")
		void rolesAndAdmin() throws Exception {
			Long postId = createPost(patient1, "FREE");
			commentId(guardian1, postId, "보호자");
			commentId(other1, postId, "기타");
			commentId(admin1, postId, "관리자");

			list(patient1, postId)
					.andExpect(jsonPath("$.data[0].author.role").value("GUARDIAN"))
					.andExpect(jsonPath("$.data[0].author.admin").value(false))
					.andExpect(jsonPath("$.data[1].author.role").value("OTHER"))
					.andExpect(jsonPath("$.data[1].author.admin").value(false))
					.andExpect(jsonPath("$.data[2].author.role").value("PATIENT"))
					.andExpect(jsonPath("$.data[2].author.admin").value(true));
		}
	}

	@Nested
	@DisplayName("인증")
	class Auth {

		@Test
		@DisplayName("토큰이 없으면 모든 댓글 API가 401이다")
		void noToken() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient1, postId, "댓글");

			mockMvc.perform(get(POSTS + "/" + postId + "/comments")).andExpect(status().isUnauthorized());
			mockMvc.perform(post(POSTS + "/" + postId + "/comments").contentType(MediaType.APPLICATION_JSON)
							.content("{\"content\": \"댓글\"}"))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(put(COMMENTS + "/" + id).contentType(MediaType.APPLICATION_JSON)
							.content("{\"content\": \"댓글\"}"))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(delete(COMMENTS + "/" + id)).andExpect(status().isUnauthorized());
			assertThat(commentRepository.count()).isEqualTo(1);
			assertThat(commentRow(id).get("DELETED_AT")).isNull();
		}
	}

	@Nested
	@DisplayName("동시성 - 수정하는 사이에 커밋된 숨김·삭제가 풀리지 않는다 (6.1)")
	class Concurrent {

		@Test
		@DisplayName("다른 트랜잭션이 댓글을 잠그고 숨기는 동안 온 수정은 기다렸다가 400이 되고, 숨김은 남는다")
		void hideDuringEdit() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "댓글");

			int status = runWhileLocked(id, "hidden_at", () -> updateComment(patient2, id, "고친 댓글"));

			assertThat(status).isEqualTo(400);
			Map<String, Object> row = commentRow(id);
			assertThat(row.get("HIDDEN_AT")).isNotNull();
			assertThat(row.get("CONTENT")).isEqualTo("댓글");
			assertThat(row.get("EDITED_AT")).isNull();
		}

		@Test
		@DisplayName("다른 트랜잭션이 댓글을 잠그고 삭제 표시를 하는 동안 온 수정은 기다렸다가 404가 되고, 삭제는 남는다")
		void deleteDuringEdit() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "댓글");

			int status = runWhileLocked(id, "deleted_at", () -> updateComment(patient2, id, "고친 댓글"));

			assertThat(status).isEqualTo(404);
			Map<String, Object> row = commentRow(id);
			assertThat(row.get("DELETED_AT")).isNotNull();
			assertThat(row.get("CONTENT")).isEqualTo("댓글");
			assertThat(row.get("EDITED_AT")).isNull();
		}

		@Test
		@DisplayName("다른 트랜잭션이 댓글을 잠그고 숨기는 동안 온 삭제는 기다렸다가 200이 되고, 숨김과 삭제가 모두 남는다")
		void hideDuringDelete() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "댓글");

			int status = runWhileLocked(id, "hidden_at", () -> deleteComment(patient2, id));

			assertThat(status).isEqualTo(200);
			Map<String, Object> row = commentRow(id);
			assertThat(row.get("HIDDEN_AT")).isNotNull();
			assertThat(row.get("DELETED_AT")).isNotNull();
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("작성자의 수정과 삭제가 동시에 와도 삭제는 항상 남는다")
		void editAndDeleteRace() throws Exception {
			Long postId = createPost(patient1, "FREE");
			Long id = commentId(patient2, postId, "댓글");

			List<Integer> statuses = runConcurrently(List.of(
					() -> updateComment(patient2, id, "고친 댓글"),
					() -> deleteComment(patient2, id)));

			assertThat(statuses.get(1)).isEqualTo(200);
			assertThat(statuses.get(0)).isIn(200, 404);
			assertThat(commentRow(id).get("DELETED_AT")).isNotNull();
			list(patient2, postId).andExpect(jsonPath("$.data", hasSize(0)));
		}

		/**
		 * 다른 트랜잭션에서 댓글 행을 SELECT ... FOR UPDATE로 잠그고 column을 채운 채 커밋하지 않고 둔다.
		 * 그 사이 request를 보내고, request가 잠금을 기다리는 것을 H2 세션 목록(BLOCKER_ID)으로 확인한 뒤 커밋한다.
		 * request의 상태 코드를 돌려준다.
		 */
		private int runWhileLocked(Long commentId, String column, Callable<ResultActions> request) throws Exception {
			ExecutorService pool = Executors.newFixedThreadPool(2);
			CountDownLatch locked = new CountDownLatch(1);
			CountDownLatch release = new CountDownLatch(1);
			try {
				Future<?> holder = pool.submit(() -> tx.executeWithoutResult(s -> {
					jdbc.queryForObject("select id from community_comment where id = ? for update", Long.class, commentId);
					jdbc.update("update community_comment set " + column + " = ? where id = ?",
							Timestamp.valueOf(LocalDateTime.of(2026, 12, 16, 12, 0)), commentId);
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
				.andExpect(jsonPath("$.message").value(MSG_POST_NOT_FOUND));
	}

	private void expectCommentNotFound(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.data").value(nullValue()))
				.andExpect(jsonPath("$.message").value(MSG_COMMENT_NOT_FOUND));
	}

	/** 글을 쓰고 id를 돌려준다. */
	private Long createPost(String token, String board) throws Exception {
		String body = raw(post(POSTS), token, """
				{"board": "%s", "title": "제목", "content": "본문"}
				""".formatted(board))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	private void hidePost(Long postId) {
		jdbc.update("update community_post set hidden_at = ? where id = ?", SOME_TIME, postId);
	}

	private void hideComment(Long commentId) {
		jdbc.update("update community_comment set hidden_at = ? where id = ?", SOME_TIME, commentId);
	}

	private Map<String, Object> commentRow(Long commentId) {
		return jdbc.queryForMap("select * from community_comment where id = ?", commentId);
	}

	/** content는 JSON 문자열 안에 그대로 들어간다. 따옴표는 쓰지 않고, \t·\n·\\u는 이스케이프한 채로 넘긴다. */
	private ResultActions comment(String token, Long postId, String content) throws Exception {
		return raw(post(POSTS + "/" + postId + "/comments"), token, """
				{"content": "%s"}
				""".formatted(content));
	}

	private ResultActions reply(String token, Long postId, Long parentId, String content) throws Exception {
		return raw(post(POSTS + "/" + postId + "/comments"), token, """
				{"content": "%s", "parentId": %d}
				""".formatted(content, parentId));
	}

	private Long commentId(String token, Long postId, String content) throws Exception {
		return idOf(comment(token, postId, content));
	}

	private Long replyId(String token, Long postId, Long parentId, String content) throws Exception {
		return idOf(reply(token, postId, parentId, content));
	}

	private Long idOf(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	private ResultActions list(String token, Long postId) throws Exception {
		return mockMvc.perform(get(POSTS + "/" + postId + "/comments").header("Authorization", token));
	}

	private ResultActions updateComment(String token, Long commentId, String content) throws Exception {
		return raw(put(COMMENTS + "/" + commentId), token, """
				{"content": "%s"}
				""".formatted(content));
	}

	private ResultActions deleteComment(String token, Long commentId) throws Exception {
		return mockMvc.perform(delete(COMMENTS + "/" + commentId).header("Authorization", token));
	}

	private ResultActions raw(MockHttpServletRequestBuilder request, String token, String json) throws Exception {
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
