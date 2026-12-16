package com.gutlog.domain.guardian.medication.controller;

import com.gutlog.domain.guardian.medication.service.GuardianMedicationService;
import com.gutlog.domain.record.medication.dto.response.DailyMedicationResponse;
import com.gutlog.domain.record.medication.dto.response.MedicationLogResponse;
import com.gutlog.domain.record.medication.dto.response.MedicationToggleResponse;
import com.gutlog.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 보호자의 환자 복약 기록 API (G13). 요청·응답 본문은 환자의 복약 API(/api/record/medication)와 같다.
 * 공개 범위를 만족하지 않으면 404다.
 * 요청 형식 검증(파라미터 누락·변환)은 권한 검사보다 먼저 돌아 400이 먼저 나간다.
 */
@RestController
@RequestMapping("/api/guardian/patients/{patientId}/record/medication")
@RequiredArgsConstructor
public class GuardianMedicationController {
	private final GuardianMedicationService guardianMedicationService;

	//날짜별 조회 (VIEW)
	@GetMapping("/daily")
	public ApiResponse<DailyMedicationResponse> getDailyMedication(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@RequestParam LocalDate date) {
		return ApiResponse.success(guardianMedicationService.getDailyMedication(userId, patientId, date));
	}

	//기간 조회 (VIEW)
	@GetMapping
	public ApiResponse<List<MedicationLogResponse>> getMedicationLogsByPeriod(@AuthenticationPrincipal Long userId,
			@PathVariable Long patientId, @RequestParam LocalDate from, @RequestParam LocalDate to) {
		return ApiResponse.success(guardianMedicationService.getMedicationLogsByPeriod(userId, patientId, from, to));
	}

	//체크 토글 (EDIT)
	@PostMapping("/{userMedicineId}/{takenDate}/{doseNumber}/toggle")
	public ApiResponse<MedicationToggleResponse> toggleMedicationLog(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable Long userMedicineId, @PathVariable LocalDate takenDate, @PathVariable int doseNumber) {
		return ApiResponse.success(guardianMedicationService.toggleMedicationLog(userId, patientId, userMedicineId, takenDate, doseNumber));
	}
}
