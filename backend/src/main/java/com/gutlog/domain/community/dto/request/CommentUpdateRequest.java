package com.gutlog.domain.community.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 댓글 수정 요청. 내용을 전체 교체한다. 검증은 작성과 같다. (design.md 5.3, D3)
 */
public record CommentUpdateRequest(
		@NotBlank(message = "댓글을 입력해주세요.")
		@Size(max = 1000, message = "댓글은 1000자 이하로 입력해주세요.")
		String content
) {
	public CommentUpdateRequest {
		content = CommunityText.strip(content);
	}
}
