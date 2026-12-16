package com.gutlog.domain.guardian.link.entity;

import com.gutlog.domain.user.entity.User;
import com.gutlog.global.common.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 환자가 건강정보를 보호자에게 보여주는 데 동의한 내역. (design.md 8장, Q18)
 * 연결 후 처음 공개할 때 한 번 받고, 해제 후 재연결하면 다시 받는다.
 * 동의 내역이므로 지우지 않는다. 연결을 해제해 guardian_link 행이 지워져도 이 행은 남는다.
 * 현재 연결의 동의는 GuardianLink.consent가 가리킨다.
 */
@Entity
@Getter
@Table(name = "guardian_share_consent",
		indexes = {
				@Index(name = "idx_guardian_share_consent_patient", columnList = "patient_id"),
				@Index(name = "idx_guardian_share_consent_guardian", columnList = "guardian_id")
		})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GuardianShareConsent extends BaseTimeEntity {
	/** 지금 보여주는 동의 문서의 버전. docs/guardian/consent.md, 프론트의 동의 문서와 같아야 한다. */
	public static final String CURRENT_DOCUMENT_VERSION = "2026-12-10";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "patient_id", nullable = false)
	private User patient;

	/** 동의할 때 연결돼 있던 보호자 */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "guardian_id", nullable = false)
	private User guardian;

	@Column(nullable = false, length = 20)
	private String documentVersion;

	@Column(nullable = false)
	private LocalDateTime consentedAt;

	private GuardianShareConsent(User patient, User guardian, String documentVersion, LocalDateTime consentedAt) {
		this.patient = patient;
		this.guardian = guardian;
		this.documentVersion = documentVersion;
		this.consentedAt = consentedAt;
	}

	/** 연결의 환자·보호자와 동의한 문서 버전·시각을 적는다. */
	public static GuardianShareConsent of(GuardianLink link, String documentVersion, LocalDateTime consentedAt) {
		return new GuardianShareConsent(link.getPatient(), link.getGuardian(), documentVersion, consentedAt);
	}
}
