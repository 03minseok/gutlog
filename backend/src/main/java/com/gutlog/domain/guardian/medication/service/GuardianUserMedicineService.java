package com.gutlog.domain.guardian.medication.service;

import com.gutlog.domain.guardian.access.GuardianAccessChecker;
import com.gutlog.domain.guardian.link.entity.AccessMode;
import com.gutlog.domain.guardian.link.entity.GuardianRecordType;
import com.gutlog.domain.record.medication.dto.request.UserMedicineCreateRequest;
import com.gutlog.domain.record.medication.dto.request.UserMedicineUpdateRequest;
import com.gutlog.domain.record.medication.dto.response.UserMedicineResponse;
import com.gutlog.domain.record.medication.service.UserMedicineService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 보호자가 환자의 복용 약을 관리하는 서비스 (G14).
 * guardianId는 요청한 보호자, patientId는 경로의 환자다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuardianUserMedicineService {
	private final GuardianAccessChecker accessChecker;
	private final UserMedicineService userMedicineService;

	// 환자의 복용 약 목록(끊지 않은 약)을 조회한다
	// design.md 3.3(VIEW), 3.4, 4.3, C3
	public List<UserMedicineResponse> getMedicines(Long guardianId, Long patientId) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEDICATION, AccessMode.READ);
		return userMedicineService.getMyMedicines(patientId);
	}

	// 환자의 복용 약을 보호자 작성으로 등록한다
	// design.md 3.3(EDIT), 4.3, 4.4, 5.4, Q11, C3, C6
	@Transactional
	public UserMedicineResponse createUserMedicine(Long guardianId, Long patientId, UserMedicineCreateRequest request) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEDICATION, AccessMode.WRITE);
		return userMedicineService.createUserMedicine(patientId, guardianId, request);
	}

	// 환자의 복용 약 일정을 보호자 작성으로 수정한다
	// design.md 3.3(EDIT), 4.3, 4.4, 5.4, Q11, Q13, C3, C6
	@Transactional
	public UserMedicineResponse editUserMedicine(Long guardianId, Long patientId, Long userMedicineId, UserMedicineUpdateRequest request) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEDICATION, AccessMode.WRITE);
		return userMedicineService.editUserMedicine(patientId, guardianId, userMedicineId, request);
	}

	// 환자의 복용 약을 중단한다
	// design.md 3.3(EDIT), 4.3, 5.4, Q11, C3, C6
	@Transactional
	public void deleteUserMedicine(Long guardianId, Long patientId, Long userMedicineId) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEDICATION, AccessMode.WRITE);
		userMedicineService.deleteUserMedicine(patientId, userMedicineId);
	}
}
