package com.gutlog.domain.community.service;

import com.gutlog.domain.community.dto.request.CommentCreateRequest;
import com.gutlog.domain.community.dto.request.CommentUpdateRequest;
import com.gutlog.domain.community.dto.response.CommentResponse;
import com.gutlog.domain.community.entity.CommunityComment;
import com.gutlog.domain.community.entity.CommunityPost;
import com.gutlog.domain.community.repository.CommunityCommentRepository;
import com.gutlog.domain.community.repository.CommunityPostRepository;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.exception.BusinessException;
import com.gutlog.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 커뮤니티 댓글·답글 목록·작성·수정·삭제. (design.md 4.2, 5.3, D3~D5, D8)
 * 글이 보이지 않으면(삭제, 읽을 수 없는 게시판, 남의 숨긴 글) 그 글의 댓글에 대한 모든 동작이 404다 (4.1, 6.3).
 * 게시판 권한은 CommunityAccessChecker만으로 판단하고, 역할·관리자 여부는 요청마다 DB의 사용자 행으로 판단한다 (3.1, D2).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommunityCommentService {
	private final CommunityCommentRepository commentRepository;
	private final CommunityPostRepository postRepository;
	private final UserRepository userRepository;
	private final CommunityAccessChecker accessChecker;
	private final Clock clock;

	// 글의 댓글을 전부 준다. 최상위 댓글은 오래된 순이고, 답글은 각 댓글의 replies에 오래된 순으로 붙는다
	// 글의 댓글을 작성자와 함께 한 번에 읽어 parent_id로 묶는다. 쿼리는 사용자·글·댓글 세 번이다
	// 보는 사람에 따라 숨긴 댓글이 보이거나 자리만 남거나 빠진다 (assemble 참고)
	// design.md 4.2, 5.3, 6.6, D5
	public List<CommentResponse> getComments(Long userId, Long postId) {
		User user = getUser(userId);
		getVisiblePost(user, postId);
		return assemble(commentRepository.findAllForTree(postId), userId);
	}

	// 글에 댓글을 단다. parentId가 있으면 그 최상위 댓글의 답글로 단다
	// 숨긴 글에는 작성자도 달 수 없다(400). 다른 사람에게는 숨긴 글이 없는 글이라 404다
	// 글 행은 잠그지 않는다. 댓글 INSERT만 하므로 글의 숨김·삭제를 덮어쓰지 않는다
	// design.md 4.1, 4.2, 5.3, 6.3, D4, D8, Q13, Q15
	@Transactional
	public CommentResponse createComment(Long userId, Long postId, CommentCreateRequest request) {
		User user = getUser(userId);
		CommunityPost post = getVisiblePost(user, postId);
		if (post.isHidden()) {
			throw new BusinessException(ErrorCode.COMMUNITY_HIDDEN_CONTENT);
		}
		CommunityComment comment = request.parentId() == null
				? CommunityComment.create(post, user, request.content())
				: CommunityComment.reply(post, user, getReplyableParent(postId, request.parentId(), userId), request.content());
		commentRepository.save(comment);
		return CommentResponse.of(comment, userId, List.of());
	}

	// 내 댓글의 내용을 교체한다. 숨겨진 내 댓글이나, 숨겨진 내 글에 단 내 댓글은 400이다
	// 행을 잠근 뒤 숨김·삭제 여부를 판단해, 수정 중에 커밋된 숨김·삭제를 덮어쓰지 않는다
	// 최상위 댓글이면 응답의 replies에 지금 보이는 답글을 목록과 같은 규칙으로 채운다
	// design.md 3.2, 4.2, 5.3, 6.1, D7, D8
	@Transactional
	public CommentResponse updateComment(Long userId, Long commentId, CommentUpdateRequest request) {
		User user = getUser(userId);
		CommunityComment comment = getOwnCommentForUpdate(user, commentId);
		if (comment.isHidden() || comment.getPost().isHidden()) {
			throw new BusinessException(ErrorCode.COMMUNITY_HIDDEN_CONTENT);
		}
		comment.edit(request.content(), LocalDateTime.now(clock));
		List<CommentResponse> replies = comment.isReply()
				? List.of()
				: commentRepository.findRepliesForTree(comment.getId()).stream()
						.filter(reply -> isShown(reply, userId))
						.map(reply -> CommentResponse.of(reply, userId, List.of()))
						.toList();
		return CommentResponse.of(comment, userId, replies);
	}

	// 내 댓글에 삭제 표시를 남긴다. 숨겨진 내 댓글, 숨겨진 내 글에 단 내 댓글도 지울 수 있다. 행은 지우지 않는다
	// 답글이 남아 있으면 목록에서 자리만 남는다 (Q14)
	// design.md 3.2, 4.2, 6.1, D8, Q14
	@Transactional
	public void deleteComment(Long userId, Long commentId) {
		User user = getUser(userId);
		CommunityComment comment = getOwnCommentForUpdate(user, commentId);
		comment.delete(LocalDateTime.now(clock));
	}

	// 댓글을 달 수 있는 글을 읽는다. 삭제됐거나, 읽을 수 없는 게시판이거나, 남의 숨긴 글이면 404 게시글 없음
	// 내 숨긴 글은 돌려준다. 댓글 작성이면 부르는 쪽이 400으로 막는다
	private CommunityPost getVisiblePost(User user, Long postId) {
		CommunityPost post = postRepository.findByIdAndDeletedAtIsNull(postId)
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMUNITY_POST_NOT_FOUND));
		if (!isVisible(post, user)) {
			throw new BusinessException(ErrorCode.COMMUNITY_POST_NOT_FOUND);
		}
		return post;
	}

	// 답글을 달 최상위 댓글을 읽는다
	// 없거나, 다른 글의 댓글이거나, 지웠거나, 남의 숨긴 댓글(자리만 남은 댓글 포함)이면 404 댓글 없음
	// 답글이면 400 답글 깊이, 내 숨긴 댓글이면 400 숨김
	// design.md 4.2, 5.3, 6.3, D4, D8
	private CommunityComment getReplyableParent(Long postId, Long parentId, Long userId) {
		CommunityComment parent = commentRepository.findById(parentId)
				.filter(comment -> comment.getPost().getId().equals(postId))
				.filter(comment -> isShown(comment, userId))
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMUNITY_COMMENT_NOT_FOUND));
		if (parent.isReply()) {
			throw new BusinessException(ErrorCode.COMMUNITY_REPLY_DEPTH);
		}
		if (parent.isHidden()) {
			throw new BusinessException(ErrorCode.COMMUNITY_HIDDEN_CONTENT);
		}
		return parent;
	}

	// 댓글 행을 잠그고 읽은 뒤, 지웠거나 작성자가 아니거나(관리자 포함) 글이 보이지 않으면 404 댓글 없음
	// 잠그기 전에 같은 댓글을 읽지 않는다. 먼저 읽으면 잠근 뒤에도 예전 값으로 판단한다 (C04 S4)
	private CommunityComment getOwnCommentForUpdate(User user, Long commentId) {
		CommunityComment comment = commentRepository.findByIdForUpdate(commentId)
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMUNITY_COMMENT_NOT_FOUND));
		if (comment.isDeleted()
				|| !isAuthor(comment, user.getId())
				|| comment.getPost().isDeleted()
				|| !isVisible(comment.getPost(), user)) {
			throw new BusinessException(ErrorCode.COMMUNITY_COMMENT_NOT_FOUND);
		}
		return comment;
	}

	// 댓글 목록을 보는 사람 기준으로 조립한다 (4.2)
	// - 답글: 지웠으면 빠지고(쿼리에서 이미 뺀다), 숨겼으면 작성자에게만 hidden: true로 보인다
	// - 최상위 댓글: 보이면 그대로, 지웠거나 남이 숨겼으면 보는 사람에게 보이는 답글이 있을 때만 자리만 남긴다
	// rows는 id 오름차순이라 최상위 댓글과 답글 모두 오래된 순을 유지한다
	private List<CommentResponse> assemble(List<CommunityComment> rows, Long viewerId) {
		List<CommunityComment> topLevels = new ArrayList<>();
		Map<Long, List<CommentResponse>> repliesByParent = new HashMap<>();
		for (CommunityComment comment : rows) {
			if (!comment.isReply()) {
				topLevels.add(comment);
			} else if (isShown(comment, viewerId)) {
				repliesByParent.computeIfAbsent(comment.getParent().getId(), id -> new ArrayList<>())
						.add(CommentResponse.of(comment, viewerId, List.of()));
			}
		}
		List<CommentResponse> result = new ArrayList<>();
		for (CommunityComment topLevel : topLevels) {
			List<CommentResponse> replies = repliesByParent.getOrDefault(topLevel.getId(), List.of());
			if (isShown(topLevel, viewerId)) {
				result.add(CommentResponse.of(topLevel, viewerId, replies));
			} else if (!replies.isEmpty()) {
				result.add(CommentResponse.placeholder(topLevel, replies));
			}
		}
		return result;
	}

	// 이 사람에게 내용이 보이는 댓글인지. 지우지 않았고, 숨겼다면 작성자 본인일 때만
	private boolean isShown(CommunityComment comment, Long viewerId) {
		return !comment.isDeleted() && (!comment.isHidden() || isAuthor(comment, viewerId));
	}

	// 이 사람에게 보이는 글인지. 읽을 수 있는 게시판이고, 숨겼다면 작성자 본인일 때만. 삭제 여부는 부르는 쪽이 본다
	private boolean isVisible(CommunityPost post, User user) {
		return accessChecker.canRead(user, post.getBoard())
				&& (!post.isHidden() || post.getAuthor().getId().equals(user.getId()));
	}

	private boolean isAuthor(CommunityComment comment, Long userId) {
		return comment.getAuthor().getId().equals(userId);
	}

	private User getUser(Long userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}
}
