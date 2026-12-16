package com.gutlog.domain.guardian.link.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * 환자의 건강정보 공개 동의. 화면에 보여준 동의 문서의 버전을 보낸다. (design.md 8장)
 * 빠지거나 비어 있으면 400이다. 서버의 현재 버전과 다르면 서비스에서 400(G009)이다.
 */
public record GuardianConsentRequest(
		@NotBlank(message = "동의 문서 버전은 필수입니다.")
		String documentVersion
) {
}
