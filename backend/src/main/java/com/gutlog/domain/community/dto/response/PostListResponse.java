package com.gutlog.domain.community.dto.response;

import java.util.List;

/**
 * 글 목록 한 페이지. (design.md 5.2)
 * page는 1부터다. totalCount는 요청한 사람이 볼 수 있는 글 수라 사람마다 다를 수 있다 (6.4).
 * totalPages는 totalCount / size를 올림한 값이고, 글이 없으면 0이다.
 * 마지막 페이지보다 큰 page는 posts가 비어 있고 개수는 그대로다.
 */
public record PostListResponse(
		List<PostSummaryResponse> posts,
		int page,
		int size,
		long totalCount,
		long totalPages
) {
	public static PostListResponse of(List<PostSummaryResponse> posts, int page, int size, long totalCount) {
		long totalPages = (totalCount + size - 1) / size;
		return new PostListResponse(posts, page, size, totalCount, totalPages);
	}
}
