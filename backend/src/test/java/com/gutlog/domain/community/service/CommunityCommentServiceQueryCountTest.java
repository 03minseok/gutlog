package com.gutlog.domain.community.service;

import com.gutlog.domain.community.dto.response.CommentResponse;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 댓글 목록 조회의 실제 SQL 개수를 센다 (C06, design.md 6.6).
 * 답글 컬렉션이나 작성자를 지연 로딩으로 따라가면 댓글 수만큼 쿼리가 늘어난다.
 * Hibernate 통계를 테스트에서만 켜고, 사용자 1 + 글 1 + 댓글(작성자 포함) 1 = 3번인지 확인한다.
 */
@DataJpaTest
@Import({CommunityCommentService.class, CommunityAccessChecker.class, ClockConfig.class})
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class CommunityCommentServiceQueryCountTest {

	private static final LocalDateTime SOME_TIME = LocalDateTime.of(2026, 12, 16, 9, 0);

	@Autowired CommunityCommentService commentService;
	@Autowired UserRepository userRepository;
	@Autowired CommunityPostRepository postRepository;
	@Autowired CommunityCommentRepository commentRepository;
	@Autowired EntityManager em;

	private Statistics statistics;
	private User viewer;
	private CommunityPost post;

	@BeforeEach
	void setUp() {
		statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
		viewer = userRepository.save(User.create("viewer", "ENCODED", "보는사람", Role.PATIENT, IbdType.CROHNS_DISEASE));
		User postAuthor = userRepository.save(User.create("writer", "ENCODED", "글쓴이", Role.PATIENT, IbdType.CROHNS_DISEASE));
		post = postRepository.save(CommunityPost.create(BoardType.FREE, postAuthor, "글", "본문"));
	}

	/**
	 * 작성자가 모두 다른 최상위 댓글 count개. 댓글마다 다른 사람의 답글 2개를 단다.
	 * 지워서 자리만 남는 댓글(답글 1개)과 숨긴 답글도 하나씩 섞는다.
	 */
	private void saveComments(int count) {
		for (int i = 0; i < count; i++) {
			User author = newUser("c" + i);
			CommunityComment top = commentRepository.save(CommunityComment.create(post, author, "댓글" + i));
			commentRepository.save(CommunityComment.reply(post, newUser("r" + i + "a"), top, "답글a"));
			commentRepository.save(CommunityComment.reply(post, newUser("r" + i + "b"), top, "답글b"));
		}
		CommunityComment removed = CommunityComment.create(post, newUser("removed"), "지운 댓글");
		removed.delete(SOME_TIME);
		commentRepository.save(removed);
		commentRepository.save(CommunityComment.reply(post, newUser("underRemoved"), removed, "자리 밑 답글"));
		CommunityComment hiddenReply = CommunityComment.reply(post, newUser("hidden"), removed, "숨긴 답글");
		hiddenReply.hide(SOME_TIME);
		commentRepository.save(hiddenReply);
	}

	private User newUser(String name) {
		return userRepository.save(User.create(name, "ENCODED", name, Role.GUARDIAN, null));
	}

	/** 1차 캐시를 비우고 통계를 초기화해서, 이후 조회가 전부 실제 DB 쿼리로 세어지게 한다. */
	private void resetPersistenceContextAndStatistics() {
		em.flush();
		em.clear();
		statistics.clear();
	}

	@ParameterizedTest(name = "최상위 댓글 {0}개")
	@ValueSource(ints = {1, 5, 30})
	@DisplayName("댓글·답글 수와 관계없이 쿼리는 3번이다 (사용자·글·댓글)")
	void constantQueries(int count) {
		saveComments(count);
		resetPersistenceContextAndStatistics();

		List<CommentResponse> result = commentService.getComments(viewer.getId(), post.getId());

		assertThat(result).hasSize(count + 1);
		assertThat(result.subList(0, count)).allSatisfy(c -> assertThat(c.replies()).hasSize(2));
		assertThat(result.get(count).deleted()).isTrue();
		assertThat(result.get(count).replies()).hasSize(1);
		// 작성자 닉네임까지 응답에 들어간 뒤에 센다 (지연 로딩이 있으면 여기서 늘어난다)
		assertThat(result.subList(0, count)).extracting(c -> c.author().nickname()).doesNotContainNull();
		assertThat(result.stream().flatMap(c -> c.replies().stream()))
				.extracting(r -> r.author().nickname()).doesNotContainNull();
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
	}

	@Test
	@DisplayName("댓글이 없는 글도 3번이다")
	void noComments() {
		resetPersistenceContextAndStatistics();

		List<CommentResponse> result = commentService.getComments(viewer.getId(), post.getId());

		assertThat(result).isEmpty();
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
	}
}
