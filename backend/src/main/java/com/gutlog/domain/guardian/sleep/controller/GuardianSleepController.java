package com.gutlog.domain.guardian.sleep.controller;

import com.gutlog.domain.guardian.sleep.service.GuardianSleepService;
import com.gutlog.domain.record.sleep.dto.request.SleepRequest;
import com.gutlog.domain.record.sleep.dto.response.SleepResponse;
import com.gutlog.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 보호자의 환자 수면 기록 API (G12). 요청·응답 본문은 환자의 수면 API(/api/record/sleep)와 같다.
 * 날짜(일어난 날)당 한 줄이고, PUT은 등록·수정 겸용이다. 공개 범위를 만족하지 않으면 404다.
 * 요청 형식 검증(@Valid, 파라미터 변환)은 권한 검사보다 먼저 돌아 400이 먼저 나간다.
 */
@RestController
@RequestMapping("/api/guardian/patients/{patientId}/record/sleep")
@RequiredArgsConstructor
public class GuardianSleepController {
	private final GuardianSleepService guardianSleepService;

	//기간 조회 (VIEW)
	@GetMapping
	public ApiResponse<List<SleepResponse>> getSleepsByPeriod(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@RequestParam LocalDate from, @RequestParam LocalDate to) {
		return ApiResponse.success(guardianSleepService.getSleepsByPeriod(userId, patientId, from, to));
	}

	//등록·수정 (EDIT)
	@PutMapping("/{date}")
	public ApiResponse<SleepResponse> saveSleep(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable LocalDate date, @Valid @RequestBody SleepRequest request) {
		return ApiResponse.success(guardianSleepService.saveSleep(userId, patientId, date, request));
	}

	//삭제 (EDIT)
	@DeleteMapping("/{date}")
	public ApiResponse<Void> deleteSleep(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable LocalDate date) {
		guardianSleepService.deleteSleep(userId, patientId, date);
		return ApiResponse.success(null);
	}
}
