package com.gutlog.domain.community.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 댓글·답글 작성 요청. parentId는 답글일 때만 보내고, 최상위 댓글의 id여야 한다 (D4).
 * 내용은 앞뒤 공백과 보이지 않는 문자를 지운 뒤(CommunityText) 길이를 검사한다. 1~1000자. (design.md 5.3, D3)
 */
public record CommentCreateRequest(
		@NotBlank(message = "댓글을 입력해주세요.")
		@Size(max = 1000, message = "댓글은 1000자 이하로 입력해주세요.")
		String content,

		Long parentId
) {
	public CommentCreateRequest {
		content = CommunityText.strip(content);
	}
}
