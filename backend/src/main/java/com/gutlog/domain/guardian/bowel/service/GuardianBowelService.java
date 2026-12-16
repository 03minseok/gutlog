package com.gutlog.domain.guardian.bowel.service;

import com.gutlog.domain.guardian.access.GuardianAccessChecker;
import com.gutlog.domain.guardian.link.entity.AccessMode;
import com.gutlog.domain.guardian.link.entity.GuardianRecordType;
import com.gutlog.domain.record.bowel.dto.request.BowelCreateRequest;
import com.gutlog.domain.record.bowel.dto.response.BowelResponse;
import com.gutlog.domain.record.bowel.service.BowelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 보호자가 환자의 배변 기록을 다루는 서비스 (G11).
 * guardianId는 요청한 보호자, patientId는 경로의 환자다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuardianBowelService {
	private final GuardianAccessChecker accessChecker;
	private final BowelService bowelService;

	// 환자의 배변 기록을 보호자 작성으로 등록한다
	// design.md 3.3(EDIT), 4.3, 4.4, Q13
	@Transactional
	public BowelResponse createBowel(Long guardianId, Long patientId, BowelCreateRequest request) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.BOWEL, AccessMode.WRITE);
		return bowelService.createBowelRecord(patientId, guardianId, request);
	}

	// 환자의 배변 기록 하나를 조회한다
	// design.md 3.3(VIEW), 4.3
	public BowelResponse getBowel(Long guardianId, Long patientId, Long bowelRecordId) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.BOWEL, AccessMode.READ);
		return bowelService.getBowelRecord(patientId, bowelRecordId);
	}

	// 환자의 기간 내 배변 기록 목록을 조회한다
	// design.md 3.3(VIEW), 4.3
	public List<BowelResponse> getBowelsByPeriod(Long guardianId, Long patientId, LocalDate from, LocalDate to) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.BOWEL, AccessMode.READ);
		return bowelService.getAllBowelRecordsByPeriod(patientId, from, to);
	}

	// 환자의 배변 기록을 보호자 작성으로 수정한다
	// design.md 3.3(EDIT), 4.3, 4.4, Q13
	@Transactional
	public BowelResponse editBowel(Long guardianId, Long patientId, Long bowelRecordId, BowelCreateRequest request) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.BOWEL, AccessMode.WRITE);
		return bowelService.editBowelRecord(patientId, guardianId, bowelRecordId, request);
	}

	// 환자의 배변 기록을 삭제한다
	// design.md 3.3(EDIT), 4.3
	@Transactional
	public void deleteBowel(Long guardianId, Long patientId, Long bowelRecordId) {
		accessChecker.check(guardianId, patientId, GuardianRecordType.BOWEL, AccessMode.WRITE);
		bowelService.deleteBowelRecord(patientId, bowelRecordId);
	}
}
