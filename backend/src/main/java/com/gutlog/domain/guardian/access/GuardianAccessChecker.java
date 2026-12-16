package com.gutlog.domain.guardian.access;

import com.gutlog.domain.guardian.link.entity.AccessMode;
import com.gutlog.domain.guardian.link.entity.GuardianLink;
import com.gutlog.domain.guardian.link.entity.GuardianRecordType;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.exception.BusinessException;
import com.gutlog.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 보호자가 환자의 기록에 접근할 수 있는지 판단하는 공통 로직. (G07)
 * 보호자의 환자 기록 API(G10~G14)가 기존 서비스를 부르기 전에 이 메서드를 먼저 부른다.
 * 권한은 토큰에 넣지 않고 부를 때마다 guardian_link를 읽으므로, 해제나 공개 범위 축소가 다음 요청부터 바로 적용된다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuardianAccessChecker {
	private final GuardianLinkRepository linkRepository;
	private final UserRepository userRepository;

	// 보호자가 이 환자의 이 종류 기록을 읽기/쓰기 할 수 있는지 확인한다. 안 되면 예외를 던진다
	// design.md 3.3, 4.3, Q9, G07 결정(거부는 모두 GUARDIAN_ACCESS_NOT_FOUND)
	public void check(Long guardianId, Long patientId, GuardianRecordType type, AccessMode mode) {
		GuardianLink link = linkRepository.findByPatientIdAndGuardianId(patientId, guardianId)
				.orElseThrow(()->new BusinessException(ErrorCode.GUARDIAN_ACCESS_NOT_FOUND));
		if(!link.accessOf(type).allows(mode)){
			throw new BusinessException(ErrorCode.GUARDIAN_ACCESS_NOT_FOUND);
		}
	}

	// 자기 기록 API(/api/record/**, /api/my-medicines/**)를 쓸 수 있는 사용자인지 확인한다. 보호자면 예외를 던진다 (G09)
	// design.md 4.3, Q9, Q10, G09 결정(거부는 GUARDIAN_ACCESS_NOT_FOUND, 없는 사용자는 통과시켜 기존 동작 유지)
	public void checkOwnRecordAccess(Long userId) {
		userRepository.findById(userId).ifPresent(user -> {
			if (user.getRole() == Role.GUARDIAN) {
				throw new BusinessException(ErrorCode.GUARDIAN_ACCESS_NOT_FOUND);
			}
		});
	}
}
