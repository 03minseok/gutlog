package com.gutlog.domain.community.dto.request;

import com.gutlog.domain.community.entity.ReportReason;
import com.gutlog.domain.community.entity.ReportTargetType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 글·댓글 신고 요청. (design.md 5.4, D11)
 * detail은 사유가 OTHER일 때만 쓴다. OTHER면 앞뒤 공백과 보이지 않는 문자를 지운 뒤(CommunityText) 200자까지 받는다.
 * OTHER가 아니면 보내도 null로 바꿔 길이도 검사하지 않고 저장하지도 않는다. (2026-12-16 개발자 결정)
 * OTHER인데 detail이 비었는지는 서비스가 CM008로 판단한다.
 */
public record ReportCreateRequest(
		@NotNull(message = "신고할 대상의 종류를 선택해주세요.")
		ReportTargetType targetType,

		@NotNull(message = "신고할 대상을 선택해주세요.")
		Long targetId,

		@NotNull(message = "신고 사유를 선택해주세요.")
		ReportReason reason,

		@Size(max = 200, message = "신고 사유는 200자 이하로 입력해주세요.")
		String detail
) {
	public ReportCreateRequest {
		detail = reason == ReportReason.OTHER ? CommunityText.strip(detail) : null;
	}
}
