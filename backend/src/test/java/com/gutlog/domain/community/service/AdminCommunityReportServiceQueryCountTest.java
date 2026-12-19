package com.gutlog.domain.community.service;

import com.gutlog.domain.community.dto.request.AdminReportView;
import com.gutlog.domain.community.dto.response.AdminReportTargetResponse;
import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.community.entity.CommunityComment;
import com.gutlog.domain.community.entity.CommunityPost;
import com.gutlog.domain.community.entity.CommunityReport;
import com.gutlog.domain.community.entity.ReportReason;
import com.gutlog.domain.community.entity.ReportTargetType;
import com.gutlog.domain.community.repository.CommunityCommentRepository;
import com.gutlog.domain.community.repository.CommunityPostRepository;
import com.gutlog.domain.community.repository.CommunityReportRepository;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 관리자 신고 목록 조회의 실제 SQL 개수를 센다 (C08, design.md 5.5).
 * 대상마다 신고 수를 따로 세거나 작성자·댓글의 글을 지연 로딩으로 읽으면 대상 수만큼 쿼리가 늘어난다.
 * Hibernate 통계를 테스트에서만 켜고, 사용자 1 + 신고 집계 1 + 기타 상세 1 + 글 1 + 댓글 1 = 5번인지 확인한다.
 */
@DataJpaTest
@Import({AdminCommunityReportService.class, ClockConfig.class})
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class AdminCommunityReportServiceQueryCountTest {

	@Autowired AdminCommunityReportService adminReportService;
	@Autowired UserRepository userRepository;
	@Autowired CommunityPostRepository postRepository;
	@Autowired CommunityCommentRepository commentRepository;
	@Autowired CommunityReportRepository reportRepository;
	@Autowired EntityManager em;

	private Statistics statistics;
	private User admin;
	private User reporter1;
	private User reporter2;

	@BeforeEach
	void setUp() {
		statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
		admin = userRepository.save(User.create("admin", "ENCODED", "관리자", Role.PATIENT, IbdType.CROHNS_DISEASE));
		em.flush();
		em.createQuery("update User u set u.authority = com.gutlog.domain.user.entity.Authority.ADMIN where u.id = :id")
				.setParameter("id", admin.getId()).executeUpdate();
		reporter1 = userRepository.save(User.create("reporter1", "ENCODED", "신고자1", Role.PATIENT, IbdType.CROHNS_DISEASE));
		reporter2 = userRepository.save(User.create("reporter2", "ENCODED", "신고자2", Role.GUARDIAN, null));
	}

	/** 작성자가 모두 다른 글 count개와, 각 글에 다른 작성자가 단 댓글 1개. 글과 댓글마다 신고 2건(하나는 기타) */
	private void saveReportedTargets(int count, boolean withComments) {
		for (int i = 0; i < count; i++) {
			User author = userRepository.save(User.create("author" + i, "ENCODED", "작성자" + i, Role.PATIENT, IbdType.CROHNS_DISEASE));
			CommunityPost post = postRepository.save(CommunityPost.create(BoardType.FREE, author, "글" + i, "본문"));
			reportTwice(ReportTargetType.POST, post.getId());
			if (withComments) {
				User commenter = userRepository.save(User.create("commenter" + i, "ENCODED", "댓글러" + i, Role.OTHER, null));
				CommunityComment comment = commentRepository.save(CommunityComment.create(post, commenter, "댓글"));
				reportTwice(ReportTargetType.COMMENT, comment.getId());
			}
		}
	}

	private void reportTwice(ReportTargetType type, Long id) {
		reportRepository.save(CommunityReport.create(reporter1, type, id, ReportReason.SPAM, null));
		reportRepository.save(CommunityReport.create(reporter2, type, id, ReportReason.OTHER, "기타 사유"));
	}

	/** 1차 캐시를 비우고 통계를 초기화해서, 이후 조회가 전부 실제 DB 쿼리로 세어지게 한다. */
	private void resetPersistenceContextAndStatistics() {
		em.flush();
		em.clear();
		statistics.clear();
	}

	@ParameterizedTest(name = "글·댓글 각 {0}개")
	@ValueSource(ints = {1, 5, 20})
	@DisplayName("대상 수와 관계없이 쿼리는 5번이고, 대상마다 따로 세거나 지연 로딩하지 않는다")
	void constantQueries(int count) {
		saveReportedTargets(count, true);
		resetPersistenceContextAndStatistics();

		List<AdminReportTargetResponse> result = adminReportService.getTargets(admin.getId(), AdminReportView.PENDING);

		assertThat(result).hasSize(count * 2);
		assertThat(result).extracting(AdminReportTargetResponse::pendingCount).containsOnly(2L);
		assertThat(result).extracting(AdminReportTargetResponse::otherDetails).containsOnly(List.of("기타 사유"));
		// 작성자 닉네임과 댓글의 글 정보까지 응답에 들어간 뒤에 센다 (지연 로딩이 있으면 여기서 늘어난다)
		assertThat(result).extracting(r -> r.author().nickname()).doesNotContainNull();
		assertThat(result).extracting(AdminReportTargetResponse::board).containsOnly(BoardType.FREE);
		assertThat(result).extracting(AdminReportTargetResponse::postId).doesNotContainNull();
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(5);
	}

	@Test
	@DisplayName("신고된 댓글이 없으면 댓글 쿼리를 보내지 않아 4번이다")
	void postsOnly() {
		saveReportedTargets(3, false);
		resetPersistenceContextAndStatistics();

		List<AdminReportTargetResponse> result = adminReportService.getTargets(admin.getId(), AdminReportView.PENDING);

		assertThat(result).hasSize(3);
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(4);
	}

	@Test
	@DisplayName("신고가 없으면 사용자·신고 집계 2번이다")
	void empty() {
		resetPersistenceContextAndStatistics();

		List<AdminReportTargetResponse> result = adminReportService.getTargets(admin.getId(), AdminReportView.HIDDEN);

		assertThat(result).isEmpty();
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
	}
}
