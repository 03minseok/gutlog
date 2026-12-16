package com.gutlog.domain.guardian.weight.service;

import com.gutlog.domain.guardian.access.GuardianAccessChecker;
import com.gutlog.domain.guardian.link.entity.AccessMode;
import com.gutlog.domain.guardian.link.entity.GuardianRecordType;
import com.gutlog.domain.record.weight.dto.request.WeightRequest;
import com.gutlog.domain.record.weight.dto.response.WeightResponse;
import com.gutlog.domain.record.weight.service.WeightService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 보호자가 환자의 체중 기록을 다루는 서비스 (G12).
 * guardianId는 요청한 보호자, patientId는 경로의 환자다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuardianWeightService {
	private final GuardianAccessChecker accessChecker;
	private final WeightService weightService;

	// 환자의 기간 내 체중 기록 목록을 조회한다
	// design.md 3.3(VIEW), 4.3
	public List<WeightResponse> getWeightsByPeriod(Long guardianId, Long patientId, LocalDate from, LocalDate to) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.WEIGHT, AccessMode.READ);
		return weightService.getWeightRecordsByPeriod(patientId, from, to);
	}

	// 환자의 그 날짜 체중을 보호자 작성으로 등록하거나 덮어쓴다
	// design.md 3.3(EDIT), 4.3, 4.4, Q13
	@Transactional
	public WeightResponse saveWeight(Long guardianId, Long patientId, LocalDate date, WeightRequest request) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.WEIGHT, AccessMode.WRITE);
		return weightService.saveWeightRecord(patientId, guardianId, date, request);
	}

	// 환자의 그 날짜 체중 기록을 삭제한다
	// design.md 3.3(EDIT), 4.3
	@Transactional
	public void deleteWeight(Long guardianId, Long patientId, LocalDate date) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.WEIGHT, AccessMode.WRITE);
		weightService.deleteWeightRecord(patientId, date);
	}
}
