package com.gutlog.domain.community.dto.response;

import java.util.List;

/**
 * 글 목록 한 페이지. (design.md 5.2)
 * nextCursor는 다음 요청의 cursor로 보낼 값이고, 다음 페이지가 없으면 null이다.
 */
public record PostListResponse(
		List<PostSummaryResponse> posts,
		Long nextCursor
) {
}
