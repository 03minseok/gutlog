package com.gutlog.domain.guardian.meal.service;

import com.gutlog.domain.guardian.access.GuardianAccessChecker;
import com.gutlog.domain.guardian.link.entity.AccessMode;
import com.gutlog.domain.guardian.link.entity.GuardianRecordType;
import com.gutlog.domain.record.meal.dto.request.MealCreateRequest;
import com.gutlog.domain.record.meal.dto.response.FoodResponse;
import com.gutlog.domain.record.meal.dto.response.MealResponse;
import com.gutlog.domain.record.meal.entity.MealRecord;
import com.gutlog.domain.record.meal.service.FoodService;
import com.gutlog.domain.record.meal.service.MealRecordService;
import com.gutlog.domain.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 보호자가 환자의 식사 기록을 다루는 서비스 (G10).
 * guardianId는 요청한 보호자, patientId는 경로의 환자다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuardianMealService {
	private final GuardianAccessChecker accessChecker;
	private final MealRecordService mealRecordService;
	private final FoodService foodService;

	// 환자의 식사를 보호자 작성으로 등록한다
	// design.md 3.3(EDIT), 4.3, 4.4, Q12, Q13
	@Transactional
	public MealResponse createMeal(Long guardianId, Long patientId, MealCreateRequest request) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEAL, AccessMode.WRITE);
		return mealRecordService.uploadMealRecord(patientId, guardianId, request);
	}

	// 환자의 식사 하나를 조회한다
	// design.md 3.3(VIEW), 4.3
	public MealResponse getMeal(Long guardianId, Long patientId, Long mealRecordId) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEAL, AccessMode.READ);
		return mealRecordService.getMealRecord(patientId, mealRecordId);
	}

	// 환자의 기간 내 식사 목록을 조회한다
	// design.md 3.3(VIEW), 4.3
	public List<MealResponse> getMealsByPeriod(Long guardianId, Long patientId, LocalDate from, LocalDate to) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEAL, AccessMode.READ);
		return mealRecordService.getAllMealRecordByPeriod(patientId, from, to);
	}

	// 환자의 식사를 삭제한다
	// design.md 3.3(EDIT), 4.3
	@Transactional
	public void deleteMeal(Long guardianId, Long patientId, Long mealRecordId) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEAL, AccessMode.WRITE);
		mealRecordService.deleteMealRecord(patientId, mealRecordId);
	}

	// 환자의 식사를 보호자 작성으로 수정한다
	// design.md 3.3(EDIT), 4.3, 4.4, Q12, Q13
	@Transactional
	public MealResponse editMeal(Long guardianId, Long patientId, Long mealRecordId, MealCreateRequest request) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEAL, AccessMode.WRITE);
		return mealRecordService.editMealRecord(patientId, guardianId, mealRecordId, request);
	}

	// 환자의 음식 목록(자동완성)을 조회한다
	// design.md 3.3(EDIT), Q12
	public List<FoodResponse> getFoods(Long guardianId, Long patientId) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEAL, AccessMode.WRITE);
		return foodService.getAllFoodsByUserId(patientId);
	}
}
