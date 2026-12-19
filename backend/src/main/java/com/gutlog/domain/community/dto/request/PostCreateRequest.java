package com.gutlog.domain.community.dto.request;

import com.gutlog.domain.community.entity.BoardType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 글쓰기 요청. 제목·본문은 앞뒤 공백과 보이지 않는 문자를 지운 뒤(CommunityText) 길이를 검사한다. 제목 1~100자, 본문 1~5000자. (design.md 5.2, Q9)
 */
public record PostCreateRequest(
		@NotNull(message = "게시판을 선택해주세요.")
		BoardType board,

		@NotBlank(message = "제목을 입력해주세요.")
		@Size(max = 100, message = "제목은 100자 이하로 입력해주세요.")
		String title,

		@NotBlank(message = "내용을 입력해주세요.")
		@Size(max = 5000, message = "내용은 5000자 이하로 입력해주세요.")
		String content
) {
	public PostCreateRequest {
		title = CommunityText.strip(title);
		content = CommunityText.strip(content);
	}
}
