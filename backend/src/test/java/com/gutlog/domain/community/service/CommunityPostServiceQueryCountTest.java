package com.gutlog.domain.community.service;

import com.gutlog.domain.community.dto.response.PostListResponse;
import com.gutlog.domain.community.dto.response.PostSummaryResponse;
import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.community.entity.CommunityComment;
import com.gutlog.domain.community.entity.CommunityPost;
import com.gutlog.domain.community.repository.CommunityCommentRepository;
import com.gutlog.domain.community.repository.CommunityPostRepository;
import com.gutlog.domain.user.entity.IbdType;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.config.ClockConfig;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 글 목록 조회의 실제 SQL 개수를 센다 (C05, design.md 6.4, 6.5, D6).
 * 글마다 댓글 수를 따로 세거나 작성자를 지연 로딩으로 읽으면 페이지 크기만큼 쿼리가 늘어난다.
 * Hibernate 통계를 테스트에서만 켜고, 사용자 1 + 개수 1 + 글(작성자 포함) 1 + 댓글 수 1 = 4번인지 확인한다.
 */
@DataJpaTest
@Import({CommunityPostService.class, CommunityAccessChecker.class, ClockConfig.class})
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class CommunityPostServiceQueryCountTest {

	@Autowired CommunityPostService postService;
	@Autowired UserRepository userRepository;
	@Autowired CommunityPostRepository postRepository;
	@Autowired CommunityCommentRepository commentRepository;
	@Autowired EntityManager em;

	private Statistics statistics;
	private User viewer;

	@BeforeEach
	void setUp() {
		statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
		viewer = userRepository.save(User.create("viewer", "ENCODED", "보는사람", Role.PATIENT, IbdType.CROHNS_DISEASE));
	}

	/** 작성자가 모두 다른 글 count개. 글마다 댓글 2개와 답글 1개, 지운 댓글 1개를 단다. */
	private void savePostsByDifferentAuthors(int count) {
		for (int i = 0; i < count; i++) {
			User author = userRepository.save(User.create("author" + i, "ENCODED", "작성자" + i, Role.PATIENT, IbdType.CROHNS_DISEASE));
			CommunityPost post = postRepository.save(CommunityPost.create(BoardType.FREE, author, "글" + i, "본문"));
			CommunityComment first = commentRepository.save(CommunityComment.create(post, viewer, "댓글1"));
			commentRepository.save(CommunityComment.create(post, author, "댓글2"));
			commentRepository.save(CommunityComment.reply(post, author, first, "답글"));
			CommunityComment removed = CommunityComment.create(post, viewer, "지운 댓글");
			removed.delete(LocalDateTime.of(2026, 12, 16, 9, 0));
			commentRepository.save(removed);
		}
	}

	/** 1차 캐시를 비우고 통계를 초기화해서, 이후 조회가 전부 실제 DB 쿼리로 세어지게 한다. */
	private void resetPersistenceContextAndStatistics() {
		em.flush();
		em.clear();
		statistics.clear();
	}

	@ParameterizedTest(name = "글 {0}개")
	@ValueSource(ints = {1, 5, 20})
	@DisplayName("한 페이지를 읽을 때 글 수와 관계없이 쿼리는 4번이고, 댓글 수를 글마다 따로 세지 않는다")
	void constantQueries(int postCount) {
		savePostsByDifferentAuthors(postCount);
		resetPersistenceContextAndStatistics();

		PostListResponse result = postService.getPosts(viewer.getId(), BoardType.FREE, 1, 20);

		assertThat(result.posts()).hasSize(postCount);
		assertThat(result.totalCount()).isEqualTo(postCount);
		assertThat(result.posts()).extracting(PostSummaryResponse::commentCount).containsOnly(3L);
		// 작성자 닉네임까지 응답에 들어간 뒤에 센다 (지연 로딩이 있으면 여기서 늘어난다)
		assertThat(result.posts()).extracting(p -> p.author().nickname()).doesNotContainNull();
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(4);
	}

	@Test
	@DisplayName("2페이지도 4번이다")
	void secondPage() {
		savePostsByDifferentAuthors(25);
		resetPersistenceContextAndStatistics();

		PostListResponse result = postService.getPosts(viewer.getId(), BoardType.FREE, 2, 20);

		assertThat(result.posts()).hasSize(5);
		assertThat(result.totalPages()).isEqualTo(2);
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(4);
	}

	@Test
	@DisplayName("글이 없는 게시판은 글·댓글 수 쿼리를 보내지 않아 2번이다 (사용자·개수)")
	void emptyBoard() {
		resetPersistenceContextAndStatistics();

		PostListResponse result = postService.getPosts(viewer.getId(), BoardType.FREE, 1, 20);

		assertThat(result.posts()).isEmpty();
		assertThat(result.totalPages()).isZero();
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
	}

	@ParameterizedTest(name = "page={0}")
	@ValueSource(ints = {2, Integer.MAX_VALUE})
	@DisplayName("마지막 페이지보다 큰 page는 글·댓글 수 쿼리를 보내지 않아 2번이다 (offset이 int를 넘는 page 포함)")
	void beyondLastPage(int page) {
		savePostsByDifferentAuthors(3);
		resetPersistenceContextAndStatistics();

		PostListResponse result = postService.getPosts(viewer.getId(), BoardType.FREE, page, 20);

		assertThat(result.posts()).isEmpty();
		assertThat(result.totalCount()).isEqualTo(3);
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
	}
}
