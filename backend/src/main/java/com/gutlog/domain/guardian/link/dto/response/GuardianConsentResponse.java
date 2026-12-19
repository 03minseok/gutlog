package com.gutlog.domain.guardian.link.dto.response;

import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;

import java.time.LocalDateTime;

/**
 * 현재 연결에서 환자가 동의한 문서 버전과 시각. (design.md 8장)
 */
public record GuardianConsentResponse(
		String documentVersion,
		LocalDateTime consentedAt
) {
	/** 동의가 없으면(null) null을 돌려준다. */
	public static GuardianConsentResponse fromEntity(GuardianShareConsent consent) {
		if (consent == null) {
			return null;
		}
		return new GuardianConsentResponse(consent.getDocumentVersion(), consent.getConsentedAt());
	}
}
