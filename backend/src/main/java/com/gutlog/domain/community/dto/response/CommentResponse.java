package com.gutlog.domain.community.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gutlog.domain.community.entity.CommunityComment;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 댓글 한 개. 최상위 댓글은 replies에 답글을 오래된 순으로 담고, 답글의 replies는 항상 빈 배열이다. (design.md 5.3)
 * 자리만 남은 댓글(삭제됐거나 남이 숨긴 최상위 댓글 중 보이는 답글이 있는 것)은 content·author가 null이고
 * mine·edited는 false다. 누가 썼는지 드러내지 않는다 (4.2).
 */
public record CommentResponse(
		Long id,
		AuthorResponse author,
		boolean mine,
		String content,
		boolean deleted,
		boolean hidden,
		boolean edited,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
		LocalDateTime createdAt,
		List<CommentResponse> replies
) {
	/** 내용이 보이는 댓글. 숨긴 내 댓글이면 hidden: true다. */
	public static CommentResponse of(CommunityComment comment, Long viewerId, List<CommentResponse> replies) {
		return new CommentResponse(
				comment.getId(),
				AuthorResponse.from(comment.getAuthor()),
				comment.getAuthor().getId().equals(viewerId),
				comment.getContent(),
				false,
				comment.isHidden(),
				comment.isEdited(),
				comment.getCreatedAt(),
				replies);
	}

	/** 자리만 남은 최상위 댓글. 삭제된 댓글이면 deleted: true, 남이 숨긴 댓글이면 hidden: true다. */
	public static CommentResponse placeholder(CommunityComment comment, List<CommentResponse> replies) {
		boolean deleted = comment.isDeleted();
		return new CommentResponse(
				comment.getId(),
				null,
				false,
				null,
				deleted,
				!deleted,
				false,
				comment.getCreatedAt(),
				replies);
	}
}
