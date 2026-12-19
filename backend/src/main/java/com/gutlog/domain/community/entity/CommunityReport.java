package com.gutlog.domain.community.entity;

import com.gutlog.domain.user.entity.User;
import com.gutlog.global.common.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 글·댓글 신고. (design.md 2장)
 * 대상은 target_type + target_id 한 쌍으로 가리키며 FK가 없다. 글과 댓글은 삭제 표시만 남기므로 대상 행이 사라지지 않는다 (D9).
 * 같은 사람이 같은 대상을 두 번 신고하지 못하게 UNIQUE로 막는다 (Q17, 6.2).
 * 자동 숨김과 관리자 목록은 (target_type, target_id, status) 인덱스로 찾는다 (D10).
 */
@Entity
@Getter
@Table(name = "community_report",
		uniqueConstraints = @UniqueConstraint(name = "uk_community_report_reporter_target",
				columnNames = {"reporter_id", "target_type", "target_id"}),
		indexes = @Index(name = "idx_community_report_target_status", columnList = "target_type, target_id, status"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommunityReport extends BaseTimeEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "reporter_id", nullable = false)
	private User reporter;

	@Enumerated(EnumType.STRING)
	@Column(name = "target_type", nullable = false, length = 10)
	private ReportTargetType targetType;

	@Column(name = "target_id", nullable = false)
	private Long targetId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private ReportReason reason;

	/** 사유가 OTHER일 때만 채운다. 다른 사유면 null이다 (D11). */
	@Column(length = 200)
	private String detail;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ReportStatus status;

	/** 마지막으로 처리한 관리자. 처리 전에는 null이다. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "handled_by")
	private User handledBy;

	/** 마지막으로 처리한 시각. 처리 전에는 null이다. */
	private LocalDateTime handledAt;

	private CommunityReport(User reporter, ReportTargetType targetType, Long targetId, ReportReason reason, String detail) {
		this.reporter = reporter;
		this.targetType = targetType;
		this.targetId = targetId;
		this.reason = reason;
		this.detail = detail;
		this.status = ReportStatus.PENDING;
	}

	/** 처리 대기 상태로 시작한다. detail을 버릴지(D11)는 서비스가 정해 넘긴다. */
	public static CommunityReport create(User reporter, ReportTargetType targetType, Long targetId,
			ReportReason reason, String detail) {
		return new CommunityReport(reporter, targetType, targetId, reason, detail);
	}

	/** 숨김 확정. 처리자와 시각을 남긴다. */
	public void accept(User admin, LocalDateTime now) {
		this.status = ReportStatus.ACCEPTED;
		this.handledBy = admin;
		this.handledAt = now;
	}

	/** 기각. 되살리기로 ACCEPTED에서 바뀔 때도 쓰며, 이전 처리자를 덮어쓴다 (5.5). */
	public void dismiss(User admin, LocalDateTime now) {
		this.status = ReportStatus.DISMISSED;
		this.handledBy = admin;
		this.handledAt = now;
	}
}
