package com.gutlog.domain.guardian.sleep.service;

import com.gutlog.domain.guardian.access.GuardianAccessChecker;
import com.gutlog.domain.guardian.link.entity.AccessMode;
import com.gutlog.domain.guardian.link.entity.GuardianRecordType;
import com.gutlog.domain.record.sleep.dto.request.SleepRequest;
import com.gutlog.domain.record.sleep.dto.response.SleepResponse;
import com.gutlog.domain.record.sleep.service.SleepService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 보호자가 환자의 수면 기록을 다루는 서비스 (G12).
 * guardianId는 요청한 보호자, patientId는 경로의 환자다. 날짜는 일어난 날이다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuardianSleepService {
	private final GuardianAccessChecker accessChecker;
	private final SleepService sleepService;

	// 환자의 기간 내 수면 기록 목록을 조회한다
	// design.md 3.3(VIEW), 4.3
	public List<SleepResponse> getSleepsByPeriod(Long guardianId, Long patientId, LocalDate from, LocalDate to) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.SLEEP, AccessMode.READ);
		return sleepService.getSleepRecordsByPeriod(patientId, from, to);
	}

	// 환자의 그 날짜 수면 시간을 보호자 작성으로 등록하거나 덮어쓴다
	// design.md 3.3(EDIT), 4.3, 4.4, Q13
	@Transactional
	public SleepResponse saveSleep(Long guardianId, Long patientId, LocalDate date, SleepRequest request) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.SLEEP, AccessMode.WRITE);
		return sleepService.saveSleepRecord(patientId, guardianId, date, request);
	}

	// 환자의 그 날짜 수면 기록을 삭제한다
	// design.md 3.3(EDIT), 4.3
	@Transactional
	public void deleteSleep(Long guardianId, Long patientId, LocalDate date) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.SLEEP, AccessMode.WRITE);
		sleepService.deleteSleepRecord(patientId, date);
	}
}
