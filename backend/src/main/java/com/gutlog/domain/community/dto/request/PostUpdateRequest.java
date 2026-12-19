package com.gutlog.domain.community.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 글 수정 요청. 제목과 본문을 전체 교체한다. 게시판은 바꿀 수 없어 받지 않는다 (Q10).
 * 검증은 글쓰기와 같다. (design.md 5.2, Q9)
 */
public record PostUpdateRequest(
		@NotBlank(message = "제목을 입력해주세요.")
		@Size(max = 100, message = "제목은 100자 이하로 입력해주세요.")
		String title,

		@NotBlank(message = "내용을 입력해주세요.")
		@Size(max = 5000, message = "내용은 5000자 이하로 입력해주세요.")
		String content
) {
	public PostUpdateRequest {
		title = CommunityText.strip(title);
		content = CommunityText.strip(content);
	}
}
