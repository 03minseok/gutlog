package com.gutlog.domain.guardian.weight.controller;

import com.gutlog.domain.guardian.weight.service.GuardianWeightService;
import com.gutlog.domain.record.weight.dto.request.WeightRequest;
import com.gutlog.domain.record.weight.dto.response.WeightResponse;
import com.gutlog.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 보호자의 환자 체중 기록 API (G12). 요청·응답 본문은 환자의 체중 API(/api/record/weight)와 같다.
 * 날짜당 한 줄이고, PUT은 등록·수정 겸용이다. 공개 범위를 만족하지 않으면 404다.
 * 요청 형식 검증(@Valid, 파라미터 변환)은 권한 검사보다 먼저 돌아 400이 먼저 나간다.
 */
@RestController
@RequestMapping("/api/guardian/patients/{patientId}/record/weight")
@RequiredArgsConstructor
public class GuardianWeightController {
	private final GuardianWeightService guardianWeightService;

	//기간 조회 (VIEW)
	@GetMapping
	public ApiResponse<List<WeightResponse>> getWeightsByPeriod(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@RequestParam LocalDate from, @RequestParam LocalDate to) {
		return ApiResponse.success(guardianWeightService.getWeightsByPeriod(userId, patientId, from, to));
	}

	//등록·수정 (EDIT)
	@PutMapping("/{date}")
	public ApiResponse<WeightResponse> saveWeight(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable LocalDate date, @Valid @RequestBody WeightRequest request) {
		return ApiResponse.success(guardianWeightService.saveWeight(userId, patientId, date, request));
	}

	//삭제 (EDIT)
	@DeleteMapping("/{date}")
	public ApiResponse<Void> deleteWeight(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable LocalDate date) {
		guardianWeightService.deleteWeight(userId, patientId, date);
		return ApiResponse.success(null);
	}
}
