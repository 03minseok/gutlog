package com.gutlog.domain.community.controller;

import com.gutlog.domain.community.dto.request.AdminReportView;
import com.gutlog.domain.community.dto.response.AdminReportTargetResponse;
import com.gutlog.domain.community.entity.ReportTargetType;
import com.gutlog.domain.community.service.AdminCommunityReportService;
import com.gutlog.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 관리자 커뮤니티 신고 관리. (design.md 5.5)
 * /api/admin/** 은 SecurityConfig에서 토큰의 ADMIN 권한만 허용하고, 서비스가 DB의 권한을 한 번 더 확인한다.
 */
@RestController
@RequestMapping("/api/admin/community/reports")
@RequiredArgsConstructor
public class AdminCommunityReportController {
	private final AdminCommunityReportService adminReportService;

	//신고된 대상 목록 (PENDING: 처리 대기 신고가 있는 대상, HIDDEN: 지금 숨겨진 대상)
	@GetMapping
	public ApiResponse<List<AdminReportTargetResponse>> getTargets(@AuthenticationPrincipal Long userId,
			@RequestParam AdminReportView status) {
		return ApiResponse.success(adminReportService.getTargets(userId, status));
	}

	//숨김 확정
	@PatchMapping("/{targetType}/{targetId}/hide")
	public ApiResponse<Void> hide(@AuthenticationPrincipal Long userId,
			@PathVariable ReportTargetType targetType, @PathVariable Long targetId) {
		adminReportService.hide(userId, targetType, targetId);
		return ApiResponse.success(null);
	}

	//기각
	@PatchMapping("/{targetType}/{targetId}/dismiss")
	public ApiResponse<Void> dismiss(@AuthenticationPrincipal Long userId,
			@PathVariable ReportTargetType targetType, @PathVariable Long targetId) {
		adminReportService.dismiss(userId, targetType, targetId);
		return ApiResponse.success(null);
	}

	//되살리기
	@PatchMapping("/{targetType}/{targetId}/restore")
	public ApiResponse<Void> restore(@AuthenticationPrincipal Long userId,
			@PathVariable ReportTargetType targetType, @PathVariable Long targetId) {
		adminReportService.restore(userId, targetType, targetId);
		return ApiResponse.success(null);
	}
}
