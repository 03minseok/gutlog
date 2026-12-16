package com.gutlog.domain.guardian.link.service;

import com.gutlog.domain.guardian.link.dto.request.GuardianConsentRequest;
import com.gutlog.domain.guardian.link.dto.response.GuardianConsentResponse;
import com.gutlog.domain.guardian.link.entity.GuardianLink;
import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.guardian.link.repository.GuardianShareConsentRepository;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.exception.BusinessException;
import com.gutlog.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 환자의 건강정보 공개 동의. (design.md 8장, Q18)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuardianConsentService {
	private final GuardianLinkRepository linkRepository;
	private final GuardianShareConsentRepository consentRepository;
	private final UserRepository userRepository;
	private final Clock clock;

	// design.md 8.2, 8.3, Q18-1, Q18-3
	@Transactional
	public GuardianConsentResponse agree(Long userId, GuardianConsentRequest request) {
		User patient = userRepository.findById(userId)
				.orElseThrow(()-> new BusinessException(ErrorCode.USER_NOT_FOUND));
		if(!patient.getRole().equals(Role.PATIENT)){
			throw new BusinessException(ErrorCode.GUARDIAN_LINK_NOT_FOUND);
		}
		GuardianLink link = linkRepository.findByPatientIdForUpdate(userId)
				.orElseThrow(()-> new BusinessException(ErrorCode.GUARDIAN_LINK_NOT_FOUND));
		if(!request.documentVersion().equals(GuardianShareConsent.CURRENT_DOCUMENT_VERSION)){
			throw new BusinessException(ErrorCode.CONSENT_DOCUMENT_OUTDATED);
		}
		//동의문서 요청버전과 기존 버전 같으면...
		if(link.getConsent()!=null && link.getConsent().getDocumentVersion().equals(request.documentVersion())){
			return GuardianConsentResponse.fromEntity(GuardianShareConsent.of(link, request.documentVersion(), link.getConsent().getConsentedAt()));
		}
		GuardianShareConsent consent = GuardianShareConsent.of(link, request.documentVersion(), LocalDateTime.now(clock));
		link.recordConsent(consent);
		consentRepository.save(consent);
		return GuardianConsentResponse.fromEntity(consent);
	}
}
