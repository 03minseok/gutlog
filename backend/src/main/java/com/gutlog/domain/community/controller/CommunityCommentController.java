package com.gutlog.domain.community.controller;

import com.gutlog.domain.community.dto.request.CommentCreateRequest;
import com.gutlog.domain.community.dto.request.CommentUpdateRequest;
import com.gutlog.domain.community.dto.response.CommentResponse;
import com.gutlog.domain.community.service.CommunityCommentService;
import com.gutlog.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 커뮤니티 댓글·답글 API. (design.md 5.3)
 */
@RestController
@RequestMapping("/api/community")
@RequiredArgsConstructor
public class CommunityCommentController {
	private final CommunityCommentService commentService;

	//글의 댓글 목록 (페이지 없이 전부, 최상위 댓글마다 replies 포함)
	@GetMapping("/posts/{postId}/comments")
	public ApiResponse<List<CommentResponse>> getComments(@AuthenticationPrincipal Long userId, @PathVariable Long postId) {
		return ApiResponse.success(commentService.getComments(userId, postId));
	}

	//댓글·답글 작성 (parentId는 답글일 때만)
	@PostMapping("/posts/{postId}/comments")
	public ApiResponse<CommentResponse> createComment(@AuthenticationPrincipal Long userId, @PathVariable Long postId, @Valid @RequestBody CommentCreateRequest request) {
		return ApiResponse.success(commentService.createComment(userId, postId, request));
	}

	//수정 (내용 전체 교체)
	@PutMapping("/comments/{commentId}")
	public ApiResponse<CommentResponse> updateComment(@AuthenticationPrincipal Long userId, @PathVariable Long commentId, @Valid @RequestBody CommentUpdateRequest request) {
		return ApiResponse.success(commentService.updateComment(userId, commentId, request));
	}

	//삭제 (삭제 표시만 남긴다)
	@DeleteMapping("/comments/{commentId}")
	public ApiResponse<Void> deleteComment(@AuthenticationPrincipal Long userId, @PathVariable Long commentId) {
		commentService.deleteComment(userId, commentId);
		return ApiResponse.success(null);
	}
}
