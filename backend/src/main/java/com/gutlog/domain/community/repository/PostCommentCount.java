package com.gutlog.domain.community.repository;

/**
 * 글 하나의 보이는 댓글 수. CommunityCommentRepository.countVisibleByPostIds의 결과 한 줄이다. (design.md D6, 6.5)
 */
public record PostCommentCount(Long postId, Long count) {
}
