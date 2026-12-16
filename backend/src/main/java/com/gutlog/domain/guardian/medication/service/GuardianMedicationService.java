package com.gutlog.domain.guardian.medication.service;

import com.gutlog.domain.guardian.access.GuardianAccessChecker;
import com.gutlog.domain.guardian.link.entity.AccessMode;
import com.gutlog.domain.guardian.link.entity.GuardianRecordType;
import com.gutlog.domain.record.medication.dto.response.DailyMedicationResponse;
import com.gutlog.domain.record.medication.dto.response.MedicationLogResponse;
import com.gutlog.domain.record.medication.dto.response.MedicationToggleResponse;
import com.gutlog.domain.record.medication.service.MedicationLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 보호자가 환자의 복약 기록을 다루는 서비스 (G13).
 * guardianId는 요청한 보호자, patientId는 경로의 환자다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuardianMedicationService {
	private final GuardianAccessChecker accessChecker;
	private final MedicationLogService medicationLogService;

	// 환자의 그날 복용 현황을 조회한다
	// design.md 3.3(VIEW), 3.4, 4.3
	public DailyMedicationResponse getDailyMedication(Long guardianId, Long patientId, LocalDate date) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEDICATION, AccessMode.READ);
		return medicationLogService.getDailyMedication(patientId, date);
	}

	// 환자의 기간 내 복용 기록 목록을 조회한다
	// design.md 3.3(VIEW), 3.4, 4.3
	public List<MedicationLogResponse> getMedicationLogsByPeriod(Long guardianId, Long patientId, LocalDate from, LocalDate to) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEDICATION, AccessMode.READ);
		return medicationLogService.getMedicationLogsByPeriod(patientId, from, to);
	}

	// 환자의 약 한 회차를 보호자 작성으로 체크하거나 체크를 취소한다
	// design.md 3.3(EDIT), 4.3, 4.4, Q11, Q13
	@Transactional
	public MedicationToggleResponse toggleMedicationLog(Long guardianId, Long patientId, Long userMedicineId,
			LocalDate takenDate, int doseNumber) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.MEDICATION, AccessMode.WRITE);
		return medicationLogService.toggleMedicationLog(patientId, guardianId, userMedicineId, takenDate, doseNumber);
	}
}
