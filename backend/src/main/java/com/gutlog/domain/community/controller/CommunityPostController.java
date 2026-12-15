package com.gutlog.domain.community.controller;

import com.gutlog.domain.community.dto.request.PostCreateRequest;
import com.gutlog.domain.community.dto.request.PostUpdateRequest;
import com.gutlog.domain.community.dto.response.PostDetailResponse;
import com.gutlog.domain.community.service.CommunityPostService;
import com.gutlog.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 커뮤니티 글 API. (design.md 5.2) 목록은 C05에서 추가한다.
 */
@RestController
@RequestMapping("/api/community/posts")
@RequiredArgsConstructor
public class CommunityPostController {
	private final CommunityPostService postService;

	//글쓰기
	@PostMapping
	public ApiResponse<PostDetailResponse> createPost(@AuthenticationPrincipal Long userId, @Valid @RequestBody PostCreateRequest request) {
		return ApiResponse.success(postService.createPost(userId, request));
	}

	//상세
	@GetMapping("/{postId}")
	public ApiResponse<PostDetailResponse> getPost(@AuthenticationPrincipal Long userId, @PathVariable Long postId) {
		return ApiResponse.success(postService.getPost(userId, postId));
	}

	//수정 (제목·본문 전체 교체)
	@PutMapping("/{postId}")
	public ApiResponse<PostDetailResponse> updatePost(@AuthenticationPrincipal Long userId, @PathVariable Long postId, @Valid @RequestBody PostUpdateRequest request) {
		return ApiResponse.success(postService.updatePost(userId, postId, request));
	}

	//삭제 (삭제 표시만 남긴다)
	@DeleteMapping("/{postId}")
	public ApiResponse<Void> deletePost(@AuthenticationPrincipal Long userId, @PathVariable Long postId) {
		postService.deletePost(userId, postId);
		return ApiResponse.success(null);
	}
}
