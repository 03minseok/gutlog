package com.gutlog.domain.guardian.bowel.controller;

import com.gutlog.domain.guardian.bowel.service.GuardianBowelService;
import com.gutlog.domain.record.bowel.dto.request.BowelCreateRequest;
import com.gutlog.domain.record.bowel.dto.response.BowelResponse;
import com.gutlog.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 보호자의 환자 배변 기록 API (G11). 요청·응답 본문은 환자의 배변 API(/api/record/bowel)와 같다.
 * 공개 범위를 만족하지 않으면 404다. 요청 형식 검증(@Valid, 파라미터 변환)은 권한 검사보다 먼저 돌아 400이 먼저 나간다.
 */
@RestController
@RequestMapping("/api/guardian/patients/{patientId}/record/bowel")
@RequiredArgsConstructor
public class GuardianBowelController {
	private final GuardianBowelService guardianBowelService;

	//생성 (EDIT)
	@PostMapping
	public ApiResponse<BowelResponse> createBowel(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@Valid @RequestBody BowelCreateRequest request) {
		return ApiResponse.success(guardianBowelService.createBowel(userId, patientId, request));
	}

	//조회 (VIEW)
	@GetMapping("/{bowelRecordId}")
	public ApiResponse<BowelResponse> getBowel(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable Long bowelRecordId) {
		return ApiResponse.success(guardianBowelService.getBowel(userId, patientId, bowelRecordId));
	}

	//기간 조회 (VIEW)
	@GetMapping
	public ApiResponse<List<BowelResponse>> getBowelsByPeriod(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@RequestParam LocalDate from, @RequestParam LocalDate to) {
		return ApiResponse.success(guardianBowelService.getBowelsByPeriod(userId, patientId, from, to));
	}

	//수정 (EDIT)
	@PutMapping("/{bowelRecordId}")
	public ApiResponse<BowelResponse> editBowel(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable Long bowelRecordId, @Valid @RequestBody BowelCreateRequest request) {
		return ApiResponse.success(guardianBowelService.editBowel(userId, patientId, bowelRecordId, request));
	}

	//삭제 (EDIT)
	@DeleteMapping("/{bowelRecordId}")
	public ApiResponse<Void> deleteBowel(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable Long bowelRecordId) {
		guardianBowelService.deleteBowel(userId, patientId, bowelRecordId);
		return ApiResponse.success(null);
	}
}
