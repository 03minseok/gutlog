package com.gutlog.domain.community.controller;

import com.gutlog.domain.community.dto.response.BoardResponse;
import com.gutlog.domain.community.service.CommunityBoardService;
import com.gutlog.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 커뮤니티 게시판 API. (design.md 5.1)
 */
@RestController
@RequestMapping("/api/community/boards")
@RequiredArgsConstructor
public class CommunityBoardController {
	private final CommunityBoardService boardService;

	//내가 읽을 수 있는 게시판 목록과 글쓰기 가능 여부
	@GetMapping
	public ApiResponse<List<BoardResponse>> getBoards(@AuthenticationPrincipal Long userId) {
		return ApiResponse.success(boardService.getBoards(userId));
	}
}
