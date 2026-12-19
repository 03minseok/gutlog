package com.gutlog.domain.community.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.community.entity.CommunityPost;

import java.time.LocalDateTime;

/**
 * 글 상세. (design.md 5.2 PostDetail)
 * mine은 요청한 사람이 작성자인지, hidden은 숨겨진 글인지다. 숨겨진 글은 작성자에게만 나간다 (4.1).
 * 시각은 공통 형식 yyyy-MM-ddTHH:mm:ss로 내보낸다.
 */
public record PostDetailResponse(
		Long id,
		BoardType board,
		String title,
		String content,
		AuthorResponse author,
		boolean mine,
		boolean hidden,
		boolean edited,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
		LocalDateTime editedAt,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
		LocalDateTime createdAt
) {
	public static PostDetailResponse of(CommunityPost post, Long viewerId) {
		return new PostDetailResponse(
				post.getId(),
				post.getBoard(),
				post.getTitle(),
				post.getContent(),
				AuthorResponse.from(post.getAuthor()),
				post.getAuthor().getId().equals(viewerId),
				post.isHidden(),
				post.isEdited(),
				post.getEditedAt(),
				post.getCreatedAt());
	}
}
