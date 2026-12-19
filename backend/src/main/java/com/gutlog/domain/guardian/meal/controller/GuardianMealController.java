package com.gutlog.domain.guardian.meal.controller;

import com.gutlog.domain.guardian.meal.service.GuardianMealService;
import com.gutlog.domain.record.meal.dto.request.MealCreateRequest;
import com.gutlog.domain.record.meal.dto.response.FoodResponse;
import com.gutlog.domain.record.meal.dto.response.MealResponse;
import com.gutlog.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 보호자의 환자 식사 기록 API (G10). 요청·응답 본문은 환자의 식사 API(/api/record/meal)와 같다.
 * 공개 범위를 만족하지 않으면 404다. 요청 형식 검증(@Valid, 파라미터 변환)은 권한 검사보다 먼저 돌아 400이 먼저 나간다.
 */
@RestController
@RequestMapping("/api/guardian/patients/{patientId}/record/meal")
@RequiredArgsConstructor
public class GuardianMealController {
	private final GuardianMealService guardianMealService;

	//생성 (EDIT)
	@PostMapping
	public ApiResponse<MealResponse> createMeal(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@Valid @RequestBody MealCreateRequest request) {
		return ApiResponse.success(guardianMealService.createMeal(userId, patientId, request));
	}

	//조회 (VIEW)
	@GetMapping("/{mealRecordId}")
	public ApiResponse<MealResponse> getMeal(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable Long mealRecordId) {
		return ApiResponse.success(guardianMealService.getMeal(userId, patientId, mealRecordId));
	}

	//기간 조회 (VIEW)
	@GetMapping
	public ApiResponse<List<MealResponse>> getMealsByPeriod(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@RequestParam LocalDate from, @RequestParam LocalDate to) {
		return ApiResponse.success(guardianMealService.getMealsByPeriod(userId, patientId, from, to));
	}

	//삭제 (EDIT)
	@DeleteMapping("/{mealRecordId}")
	public ApiResponse<Void> deleteMeal(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable Long mealRecordId) {
		guardianMealService.deleteMeal(userId, patientId, mealRecordId);
		return ApiResponse.success(null);
	}

	//수정 (EDIT)
	@PutMapping("/{mealRecordId}")
	public ApiResponse<MealResponse> editMeal(@AuthenticationPrincipal Long userId, @PathVariable Long patientId,
			@PathVariable Long mealRecordId, @Valid @RequestBody MealCreateRequest request) {
		return ApiResponse.success(guardianMealService.editMeal(userId, patientId, mealRecordId, request));
	}

	//환자의 음식 목록 (EDIT, Q12)
	@GetMapping("/foods")
	public ApiResponse<List<FoodResponse>> getFoods(@AuthenticationPrincipal Long userId, @PathVariable Long patientId) {
		return ApiResponse.success(guardianMealService.getFoods(userId, patientId));
	}
}
