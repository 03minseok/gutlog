package com.gutlog.domain.community.controller;

import com.gutlog.domain.community.dto.request.PostCreateRequest;
import com.gutlog.domain.community.dto.request.PostUpdateRequest;
import com.gutlog.domain.community.dto.response.PostDetailResponse;
import com.gutlog.domain.community.dto.response.PostListResponse;
import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.community.service.CommunityPostService;
import com.gutlog.global.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 커뮤니티 글 API. (design.md 5.2)
 */
@RestController
@RequestMapping("/api/community/posts")
@RequiredArgsConstructor
public class CommunityPostController {
	private static final String PAGE_MESSAGE = "페이지는 1 이상이어야 합니다.";
	private static final String SIZE_MESSAGE = "한 번에 1~50개까지 조회할 수 있습니다.";

	private final CommunityPostService postService;

	//목록 (최신순, 페이지 번호 방식). page는 1부터다
	//page·size 범위를 벗어나면 HandlerMethodValidationException으로 400이다
	@GetMapping
	public ApiResponse<PostListResponse> getPosts(
			@AuthenticationPrincipal Long userId,
			@RequestParam BoardType board,
			@RequestParam(defaultValue = "1") @Min(value = 1, message = PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = "20")
			@Min(value = 1, message = SIZE_MESSAGE) @Max(value = 50, message = SIZE_MESSAGE) int size) {
		return ApiResponse.success(postService.getPosts(userId, board, page, size));
	}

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
