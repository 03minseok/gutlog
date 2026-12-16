package com.gutlog.domain.guardian.medication.controller;

import com.gutlog.domain.guardian.medication.service.GuardianUserMedicineService;
import com.gutlog.domain.record.medication.dto.request.UserMedicineCreateRequest;
import com.gutlog.domain.record.medication.dto.request.UserMedicineUpdateRequest;
import com.gutlog.domain.record.medication.dto.response.UserMedicineResponse;
import com.gutlog.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 보호자의 환자 복용 약 관리 API (G14). 요청·응답 본문은 환자의 내 약 API(/api/my-medicines)와 같다.
 * 공개 범위는 복약(medication)을 따른다. 만족하지 않으면 404다.
 * 요청 형식 검증(@Valid, 파라미터 변환)은 권한 검사보다 먼저 돌아 400이 먼저 나간다.
 */
@RestController
@RequestMapping("/api/guardian/patients/{patientId}/medicines")
@RequiredArgsConstructor
public class GuardianUserMedicineController {
	private final GuardianUserMedicineService guardianUserMedicineService;

	//목록 (VIEW)
	@GetMapping
	public ApiResponse<List<UserMedicineResponse>> getMedicines(@AuthenticationPrincipal Long userId, @PathVariable Long patientId) {
		return ApiResponse.success(guardianUserMedicineService.getMedicines(userId, patientId));
	}

	//등록 (EDIT)
	@PostMapping
	public ApiResponse<UserMedicineResponse> createUserMedicine(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@Valid @RequestBody UserMedicineCreateRequest request) {
		return ApiResponse.success(guardianUserMedicineService.createUserMedicine(userId, patientId, request));
	}

	//수정 (EDIT)
	@PutMapping("/{userMedicineId}")
	public ApiResponse<UserMedicineResponse> editUserMedicine(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable Long userMedicineId, @Valid @RequestBody UserMedicineUpdateRequest request) {
		return ApiResponse.success(guardianUserMedicineService.editUserMedicine(userId, patientId, userMedicineId, request));
	}

	//중단 (EDIT, 소프트 삭제)
	@DeleteMapping("/{userMedicineId}")
	public ApiResponse<Void> deleteUserMedicine(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable Long userMedicineId) {
		guardianUserMedicineService.deleteUserMedicine(userId, patientId, userMedicineId);
		return ApiResponse.success(null);
	}
}
