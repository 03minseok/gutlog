package com.gutlog.domain.community.controller;

import com.gutlog.domain.community.dto.request.ReportCreateRequest;
import com.gutlog.domain.community.service.CommunityReportService;
import com.gutlog.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 커뮤니티 글·댓글 신고 API. (design.md 5.4)
 */
@RestController
@RequestMapping("/api/community/reports")
@RequiredArgsConstructor
public class CommunityReportController {
	private final CommunityReportService reportService;

	//글·댓글 신고 (대기 신고가 3건이 되면 대상이 숨겨진다)
	@PostMapping
	public ApiResponse<Void> report(@AuthenticationPrincipal Long userId, @Valid @RequestBody ReportCreateRequest request) {
		reportService.report(userId, request);
		return ApiResponse.success(null);
	}
}
