package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.CommunityReport;
import com.gutlog.domain.community.entity.ReportReason;
import com.gutlog.domain.community.entity.ReportStatus;
import com.gutlog.domain.community.entity.ReportTargetType;
import com.gutlog.domain.user.entity.IbdType;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 신고 리포지토리. 저장·조회, 처리 기록, 같은 사람의 중복 신고 UNIQUE를 실제 H2에서 확인한다. (C02, design.md 2장, Q17)
 * 대상은 FK가 없는 target_type + target_id라서 (D9) 글·댓글 행 없이 id만으로 저장한다.
 */
@DataJpaTest
class CommunityReportRepositoryTest {

	@Autowired UserRepository userRepository;
	@Autowired CommunityReportRepository reportRepository;
	@Autowired EntityManager em;

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 12, 0);
	private static final Long TARGET_ID = 10L;

	private User reporter;
	private User otherReporter;
	private User admin;

	@BeforeEach
	void setUp() {
		reporter = userRepository.save(User.create("patient", "ENCODED", "환자", Role.PATIENT, IbdType.CROHNS_DISEASE));
		otherReporter = userRepository.save(User.create("guardian", "ENCODED", "보호자", Role.GUARDIAN, null));
		admin = userRepository.save(User.create("admin", "ENCODED", "관리자", Role.OTHER, null));
	}

	private CommunityReport report(User who, ReportTargetType type, Long targetId) {
		return reportRepository.saveAndFlush(CommunityReport.create(who, type, targetId, ReportReason.SPAM, null));
	}

	private CommunityReport reload(CommunityReport report) {
		em.flush();
		em.clear();
		return reportRepository.findById(report.getId()).orElseThrow();
	}

	@Test
	@DisplayName("저장·조회 - 신고자·대상·사유·상세가 저장되고 처리 대기로 시작한다")
	void saveAndFind() {
		CommunityReport saved = reportRepository.save(CommunityReport.create(
				reporter, ReportTargetType.COMMENT, TARGET_ID, ReportReason.OTHER, "직접 입력한 사유"));

		CommunityReport found = reload(saved);

		assertThat(found.getReporter().getId()).isEqualTo(reporter.getId());
		assertThat(found.getTargetType()).isEqualTo(ReportTargetType.COMMENT);
		assertThat(found.getTargetId()).isEqualTo(TARGET_ID);
		assertThat(found.getReason()).isEqualTo(ReportReason.OTHER);
		assertThat(found.getDetail()).isEqualTo("직접 입력한 사유");
		assertThat(found.getStatus()).isEqualTo(ReportStatus.PENDING);
		assertThat(found.getHandledBy()).isNull();
		assertThat(found.getHandledAt()).isNull();
		assertThat(found.getCreatedAt()).isNotNull();
	}

	@Test
	@DisplayName("모든 사유 - 가장 긴 값(MISINFORMATION)을 포함해 사유 5개를 모두 저장할 수 있다")
	void saveAllReasons() {
		long id = 1;
		for (ReportReason reason : ReportReason.values()) {
			reportRepository.save(CommunityReport.create(reporter, ReportTargetType.POST, id++, reason, null));
		}
		em.flush();
		em.clear();

		assertThat(reportRepository.findAll())
				.extracting(CommunityReport::getReason)
				.containsExactlyInAnyOrder(ReportReason.values());
	}

	@Test
	@DisplayName("상세 최대 길이 - 200자를 저장할 수 있다")
	void saveMaxDetail() {
		String detail = "가".repeat(200);

		CommunityReport found = reload(reportRepository.save(CommunityReport.create(
				reporter, ReportTargetType.POST, TARGET_ID, ReportReason.OTHER, detail)));

		assertThat(found.getDetail()).isEqualTo(detail);
	}

	@Test
	@DisplayName("처리 - 숨김 확정과 기각은 상태·처리자·시각을 남기고, 되살리기로 기각하면 이전 처리자를 덮어쓴다")
	void acceptThenDismiss() {
		User otherAdmin = userRepository.save(User.create("admin2", "ENCODED", "관리자2", Role.PATIENT, IbdType.ULCERATIVE_COLITIS));
		CommunityReport saved = report(reporter, ReportTargetType.POST, TARGET_ID);
		saved.accept(admin, NOW);

		CommunityReport accepted = reload(saved);
		assertThat(accepted.getStatus()).isEqualTo(ReportStatus.ACCEPTED);
		assertThat(accepted.getHandledBy().getId()).isEqualTo(admin.getId());
		assertThat(accepted.getHandledAt()).isEqualTo(NOW);

		accepted.dismiss(otherAdmin, NOW.plusDays(1));
		CommunityReport dismissed = reload(accepted);
		assertThat(dismissed.getStatus()).isEqualTo(ReportStatus.DISMISSED);
		assertThat(dismissed.getHandledBy().getId()).isEqualTo(otherAdmin.getId());
		assertThat(dismissed.getHandledAt()).isEqualTo(NOW.plusDays(1));
	}

	@Test
	@DisplayName("유니크 조건 - 같은 사람이 같은 대상을 두 번 신고하면 실패한다")
	void duplicateReportFails() {
		report(reporter, ReportTargetType.POST, TARGET_ID);

		assertThatThrownBy(() -> reportRepository.saveAndFlush(CommunityReport.create(
				reporter, ReportTargetType.POST, TARGET_ID, ReportReason.ABUSE, null)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("유니크 조건 - 처리된 신고가 있어도 같은 사람은 같은 대상을 다시 신고할 수 없다")
	void duplicateAfterHandledFails() {
		CommunityReport first = report(reporter, ReportTargetType.POST, TARGET_ID);
		first.dismiss(admin, NOW);
		reportRepository.flush();

		assertThatThrownBy(() -> reportRepository.saveAndFlush(CommunityReport.create(
				reporter, ReportTargetType.POST, TARGET_ID, ReportReason.SPAM, null)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("유니크 조건 - 다른 사람의 같은 대상 신고, 같은 사람의 다른 대상·다른 종류 신고는 저장된다")
	void notDuplicate() {
		report(reporter, ReportTargetType.POST, TARGET_ID);

		report(otherReporter, ReportTargetType.POST, TARGET_ID);
		report(reporter, ReportTargetType.POST, TARGET_ID + 1);
		report(reporter, ReportTargetType.COMMENT, TARGET_ID);

		assertThat(reportRepository.count()).isEqualTo(4);
	}
}
