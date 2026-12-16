package com.gutlog.domain.guardian.link.controller;

import com.gutlog.domain.guardian.link.dto.request.GuardianConsentRequest;
import com.gutlog.domain.guardian.link.dto.request.UpdateGuardianAccessRequest;
import com.gutlog.domain.guardian.link.dto.response.GuardianAccessResponse;
import com.gutlog.domain.guardian.link.dto.response.GuardianConsentResponse;
import com.gutlog.domain.guardian.link.dto.response.InviteCodeResponse;
import com.gutlog.domain.guardian.link.dto.response.MyGuardianResponse;
import com.gutlog.domain.guardian.link.service.GuardianConsentService;
import com.gutlog.domain.guardian.link.service.GuardianInviteCodeService;
import com.gutlog.domain.guardian.link.service.GuardianLinkService;
import com.gutlog.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 환자 쪽 보호자 연결 API. PATIENT가 아니면 모두 404다.
 */
@RestController
@RequestMapping("/api/my-guardian")
@RequiredArgsConstructor
public class MyGuardianController {
	private final GuardianInviteCodeService inviteCodeService;
	private final GuardianLinkService linkService;
	private final GuardianConsentService consentService;

	//연결된 보호자 (연결이 없으면 null)
	@GetMapping
	public ApiResponse<MyGuardianResponse> getMyGuardian(@AuthenticationPrincipal Long userId) {
		return ApiResponse.success(linkService.getMyGuardian(userId));
	}

	//보호자 연결 해제
	@DeleteMapping
	public ApiResponse<Void> disconnectMyGuardian(@AuthenticationPrincipal Long userId) {
		linkService.disconnectMyGuardian(userId);
		return ApiResponse.success(null);
	}

	//공개 범위 변경 (5개 전체 교체)
	@PutMapping("/access")
	public ApiResponse<GuardianAccessResponse> updateAccess(@AuthenticationPrincipal Long userId,
			@Valid @RequestBody UpdateGuardianAccessRequest request) {
		return ApiResponse.success(linkService.updateAccess(userId, request));
	}

	//건강정보 공개 동의 (현재 연결, design.md 8장)
	@PostMapping("/consent")
	public ApiResponse<GuardianConsentResponse> agreeConsent(@AuthenticationPrincipal Long userId,
			@Valid @RequestBody GuardianConsentRequest request) {
		return ApiResponse.success(consentService.agree(userId, request));
	}

	//현재 초대 코드 (유효한 코드가 없으면 null)
	@GetMapping("/invite-code")
	public ApiResponse<InviteCodeResponse> getInviteCode(@AuthenticationPrincipal Long userId) {
		return ApiResponse.success(inviteCodeService.getInviteCode(userId));
	}

	//발급·재발급
	@PostMapping("/invite-code")
	public ApiResponse<InviteCodeResponse> issueInviteCode(@AuthenticationPrincipal Long userId) {
		return ApiResponse.success(inviteCodeService.issueInviteCode(userId));
	}
}
