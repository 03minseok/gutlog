package com.gutlog.domain.community.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.community.entity.CommunityPost;

import java.time.LocalDateTime;

/**
 * 글 목록의 한 줄. (design.md 5.2 PostSummary)
 * 본문은 넣지 않는다. commentCount는 보이는 댓글과 답글(삭제·숨김이 아닌 것)의 수다 (D6).
 * hidden: true인 글은 작성자의 목록에만 나온다 (4.1, 6.4).
 */
public record PostSummaryResponse(
		Long id,
		BoardType board,
		String title,
		AuthorResponse author,
		boolean mine,
		boolean hidden,
		boolean edited,
		long commentCount,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
		LocalDateTime createdAt
) {
	public static PostSummaryResponse of(CommunityPost post, Long viewerId, long commentCount) {
		return new PostSummaryResponse(
				post.getId(),
				post.getBoard(),
				post.getTitle(),
				AuthorResponse.from(post.getAuthor()),
				post.getAuthor().getId().equals(viewerId),
				post.isHidden(),
				post.isEdited(),
				commentCount,
				post.getCreatedAt());
	}
}
