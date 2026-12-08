package com.gutlog.domain.record.medication.service;

import com.gutlog.domain.record.medication.dto.request.UserMedicineCreateRequest;
import com.gutlog.domain.record.medication.dto.request.UserMedicineUpdateRequest;
import com.gutlog.domain.record.medication.dto.response.UserMedicineResponse;
import com.gutlog.domain.record.medication.entity.MedicationSchedule;
import com.gutlog.domain.record.medication.entity.UserMedicine;
import com.gutlog.domain.record.medication.repository.MedicationScheduleRepository;
import com.gutlog.domain.record.medication.repository.UserMedicineRepository;
import com.gutlog.domain.record.medication.entity.Medicine;
import com.gutlog.domain.record.medication.repository.MedicineRepository;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.exception.BusinessException;
import com.gutlog.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 복용 약 관리 (목록·등록·수정·중단).
 * - "어떤 약을 먹는지"는 UserMedicine, "언제부터 어떻게 먹는지"는 MedicationSchedule에 기간별로 둔다.
 *   그래서 수정하면 이전 일정은 닫고 새 일정을 만든다. 지난 날짜는 그때 일정으로 보인다.
 * - 환자 API(UserMedicineController)와 보호자 API(GuardianUserMedicineService)가 함께 쓴다.
 *   userId는 약의 주인(환자), writerId는 저장한 사람(환자 본인 또는 보호자)이다.
 * - 환자와 보호자가 같은 약을 동시에 다뤄도 한 명씩 처리되도록 행을 잠근다. (design.md 5.4)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserMedicineService {
	private final UserMedicineRepository userMedicineRepository;
	private final MedicationScheduleRepository scheduleRepository;
	private final MedicineRepository medicineRepository;
	private final UserRepository userRepository;
	private final Clock clock;

	//내 복용 약 목록 (끊지 않은 약)
	public List<UserMedicineResponse> getMyMedicines(Long userId) {
		return scheduleRepository.findCurrentByUserId(userId).stream()
				.map(UserMedicineResponse::fromEntity)
				.toList();
	}

	//등록: 약과 첫 일정을 함께
	@Transactional
	public UserMedicineResponse createUserMedicine(Long userId, Long writerId, UserMedicineCreateRequest request) {
		// 주인 행을 잠근다. 같은 약을 동시에 등록해도 아래 중복 검사를 한 명씩 거쳐서 활성 약이 1개로 남는다.
		User user = userRepository.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		// 비활성화된 약은 새로 등록할 수 없다.
		Medicine medicine = medicineRepository.findByIdAndActiveTrue(request.medicineId())
				.orElseThrow(() -> new BusinessException(ErrorCode.MEDICINE_NOT_FOUND));
		// 같은 약을 활성 상태로 두 번 등록할 수 없다. 끊었던 약은 새로 등록할 수 있다.
		if (userMedicineRepository.existsByUserIdAndMedicineIdAndDeletedFalse(userId, medicine.getId())) {
			throw new BusinessException(ErrorCode.DUPLICATE_USER_MEDICINE);
		}
		validateDoseAmount(medicine, request.doseAmount());
		UserMedicine userMedicine = userMedicineRepository.save(UserMedicine.create(user, medicine));
		MedicationSchedule schedule = MedicationSchedule.create(
				userMedicine, LocalDate.now(clock), request.scheduleType(), request.dailyDoseCount(),
				request.intervalDays(), request.doseAmount(), request.doseMemo());
		User writer = userRepository.findById(writerId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		schedule.markWrittenBy(writer);
		scheduleRepository.save(schedule);
		return UserMedicineResponse.fromEntity(schedule);
	}

	//수정: 오늘 시작한 일정이면 덮어쓰고, 아니면 닫고 새로 만든다.
	@Transactional
	public UserMedicineResponse editUserMedicine(Long userId, Long writerId, Long userMedicineId, UserMedicineUpdateRequest request) {
		UserMedicine userMedicine = findMyActiveMedicine(userId, userMedicineId);
		validateDoseAmount(userMedicine.getMedicine(), request.doseAmount());

		LocalDate today = LocalDate.now(clock);
		MedicationSchedule current = findCurrentSchedule(userMedicineId);

		// 저장한 사람을 작성자로 남긴다. 보호자가 저장하면 "보호자 작성"으로 보인다. (design.md 4.4)
		// 덮어쓴 일정과 새 일정에만 남기고, 닫히기만 하는 이전 일정의 작성자는 바꾸지 않는다.
		User writer = userRepository.findById(writerId).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		if(current.startedOn(today)){
			current.update(request.scheduleType(), request.dailyDoseCount(), request.intervalDays(),  request.doseAmount(), request.doseMemo());
			current.markWrittenBy(writer);
			return UserMedicineResponse.fromEntity(current);
		}
		current.close(today);
		// 닫는 UPDATE를 새 일정 INSERT보다 먼저 DB에 보낸다.
		// "현재 일정은 1개"는 DB 제약이 아니라 findMyActiveMedicine의 행 잠금으로 지킨다. (design.md 5.4)
		scheduleRepository.flush();
		MedicationSchedule next = MedicationSchedule.create(
				userMedicine, today, request.scheduleType(), request.dailyDoseCount(),
				request.intervalDays(), request.doseAmount(), request.doseMemo()
		);

		next.markWrittenBy(writer);
		scheduleRepository.save(next);
		return UserMedicineResponse.fromEntity(next);
	}

	//삭제 (소프트). 현재 일정도 닫는다. 끊은 날은 복용 중에서 빠진다.
	@Transactional
	public void deleteUserMedicine(Long userId, Long userMedicineId) {
		UserMedicine userMedicine = findMyActiveMedicine(userId, userMedicineId);
		LocalDateTime now = LocalDateTime.now(clock);
		userMedicine.delete(now);
		findCurrentSchedule(userMedicineId).close(now.toLocalDate());
	}

	// 남의 약·끊은 약은 목록에 없는 약이므로 404
	// 약 행을 잠가서 읽는다. 수정·중단이 같은 약에 동시에 와도 한 명씩 처리된다.
	// 잠근 뒤에 현재 일정을 읽어야, 기다렸던 요청이 앞 요청이 바꾼 일정을 본다.
	private UserMedicine findMyActiveMedicine(Long userId, Long userMedicineId) {
		UserMedicine userMedicine = userMedicineRepository.findByIdForUpdate(userMedicineId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_MEDICINE_NOT_FOUND));
		if (!userMedicine.isOwnedBy(userId) || userMedicine.isDeleted()) {
			throw new BusinessException(ErrorCode.USER_MEDICINE_NOT_FOUND);
		}
		return userMedicine;
	}

	private MedicationSchedule findCurrentSchedule(Long userMedicineId) {
		return scheduleRepository.findCurrent(userMedicineId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND));
	}

	// 복용량 간격·범위는 제형마다 다르다. (정제 0.5정 단위, 내복액 0.1mL 단위)
	private static void validateDoseAmount(Medicine medicine, BigDecimal doseAmount) {
		if (doseAmount != null && !medicine.getDosageForm().isValidDoseAmount(doseAmount)) {
			throw new BusinessException(ErrorCode.INVALID_DOSE_AMOUNT);
		}
	}
}
