package com.gutlog.domain.guardian.access;

import com.gutlog.domain.guardian.link.dto.request.GuardianConsentRequest;
import com.gutlog.domain.guardian.link.dto.request.UpdateGuardianAccessRequest;
import com.gutlog.domain.guardian.link.entity.AccessMode;
import com.gutlog.domain.guardian.link.entity.GuardianAccess;
import com.gutlog.domain.guardian.link.entity.GuardianRecordType;
import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;
import com.gutlog.domain.guardian.link.repository.GuardianCodeAttemptRepository;
import com.gutlog.domain.guardian.link.repository.GuardianInviteCodeRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkHistoryRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.guardian.link.repository.GuardianShareConsentRepository;
import com.gutlog.domain.guardian.link.service.GuardianConnectService;
import com.gutlog.domain.guardian.link.service.GuardianConsentService;
import com.gutlog.domain.guardian.link.service.GuardianInviteCodeService;
import com.gutlog.domain.guardian.link.service.GuardianLinkService;
import com.gutlog.domain.user.entity.IbdType;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.exception.BusinessException;
import com.gutlog.global.exception.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;

import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 보호자의 환자 기록 접근 판단 통합 테스트 (G07, design.md 3.3, 4.3, Q8, Q9).
 * 연결·해제·공개 범위 변경은 이미 구현된 실제 서비스로 만들고, 판단은 실제 DB를 읽어 확인한다.
 * 아직 이 판단을 부르는 API가 없어서, 응답은 예외의 ErrorCode(404·문구)로 확인한다. 실제 HTTP 응답은 G10~G13에서 확인한다.
 * 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 */
@SpringBootTest
class GuardianAccessCheckerTest {

	private static final String MSG_ACCESS_NOT_FOUND = "기록을 찾을 수 없습니다.";

	@Autowired GuardianAccessChecker checker;
	@Autowired GuardianInviteCodeService inviteCodeService;
	@Autowired GuardianConnectService connectService;
	@Autowired GuardianLinkService linkService;
	@Autowired GuardianConsentService consentService;

	@Autowired UserRepository userRepository;
	@Autowired GuardianInviteCodeRepository inviteCodeRepository;
	@Autowired GuardianLinkRepository linkRepository;
	@Autowired GuardianLinkHistoryRepository historyRepository;
	@Autowired GuardianShareConsentRepository consentRepository;
	@Autowired GuardianCodeAttemptRepository attemptRepository;

	private Long patient1;
	private Long patient2;
	private Long patient3;
	private Long guardian1;
	private Long guardian2;
	private Long other;

	@BeforeEach
	void setUp() {
		patient1 = saveUser("patient1", "환자1", Role.PATIENT);
		patient2 = saveUser("patient2", "환자2", Role.PATIENT);
		patient3 = saveUser("patient3", "환자3", Role.PATIENT);
		guardian1 = saveUser("guardian1", "보호자1", Role.GUARDIAN);
		guardian2 = saveUser("guardian2", "보호자2", Role.GUARDIAN);
		other = saveUser("other1", "기타", Role.OTHER);
	}

	@AfterEach
	void cleanUp() {
		inviteCodeRepository.deleteAllInBatch();
		linkRepository.deleteAllInBatch();
		consentRepository.deleteAllInBatch();
		historyRepository.deleteAllInBatch();
		attemptRepository.deleteAllInBatch();
		userRepository.deleteAllInBatch();
	}

	// ===== 준비 도우미 =====

	private Long saveUser(String username, String nickname, Role role) {
		IbdType ibdType = role == Role.PATIENT ? IbdType.ULCERATIVE_COLITIS : null;
		return userRepository.save(User.create(username, "ENCODED", nickname, role, ibdType)).getId();
	}

	/**
	 * 환자가 실제 서비스로 코드를 발급받고, 보호자가 그 코드로 연결한다. 공개 범위는 전부 PRIVATE로 시작한다.
	 * 공개 범위를 열 수 있도록 환자가 건강정보 공개에 동의한다. (G26, design.md 8장)
	 */
	private void link(Long patientId, Long guardianId) {
		String code = inviteCodeService.issueInviteCode(patientId).code();
		connectService.connect(guardianId, code);
		consentService.agree(patientId, new GuardianConsentRequest(GuardianShareConsent.CURRENT_DOCUMENT_VERSION));
	}

	/** 환자가 실제 서비스로 공개 범위 5개를 바꾼다. */
	private void setAccess(Long patientId, Map<GuardianRecordType, GuardianAccess> access) {
		linkService.updateAccess(patientId, new UpdateGuardianAccessRequest(
				access.get(GuardianRecordType.MEAL),
				access.get(GuardianRecordType.BOWEL),
				access.get(GuardianRecordType.MEDICATION),
				access.get(GuardianRecordType.WEIGHT),
				access.get(GuardianRecordType.SLEEP)));
	}

	private void setAll(Long patientId, GuardianAccess value) {
		setAccess(patientId, accessMap(null, value, value));
	}

	/** target 종류만 targetValue, 나머지는 rest로 둔 공개 범위 */
	private static Map<GuardianRecordType, GuardianAccess> accessMap(GuardianRecordType target,
			GuardianAccess targetValue, GuardianAccess rest) {
		Map<GuardianRecordType, GuardianAccess> access = new EnumMap<>(GuardianRecordType.class);
		for (GuardianRecordType type : GuardianRecordType.values()) {
			access.put(type, type == target ? targetValue : rest);
		}
		return access;
	}

	// ===== 확인 도우미 =====

	private void assertAllowed(Long guardianId, Long patientId, GuardianRecordType type, AccessMode mode) {
		assertThatCode(() -> checker.check(guardianId, patientId, type, mode))
				.as("%s %s 허용", type, mode)
				.doesNotThrowAnyException();
	}

	/** 거부는 모두 GUARDIAN_ACCESS_NOT_FOUND(404, "기록을 찾을 수 없습니다.")다. (Q9) */
	private void assertDenied(Long guardianId, Long patientId, GuardianRecordType type, AccessMode mode) {
		assertThatThrownBy(() -> checker.check(guardianId, patientId, type, mode))
				.as("%s %s 거부", type, mode)
				.isInstanceOf(BusinessException.class)
				.satisfies(e -> {
					ErrorCode errorCode = ((BusinessException) e).getErrorCode();
					assertThat(errorCode).isEqualTo(ErrorCode.GUARDIAN_ACCESS_NOT_FOUND);
					assertThat(errorCode.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(e.getMessage()).isEqualTo(MSG_ACCESS_NOT_FOUND);
				});
	}

	/** 5종 × 읽기/쓰기 10가지가 모두 거부된다. */
	private void assertAllDenied(Long guardianId, Long patientId) {
		for (GuardianRecordType type : GuardianRecordType.values()) {
			for (AccessMode mode : AccessMode.values()) {
				assertDenied(guardianId, patientId, type, mode);
			}
		}
	}

	/** 5종 × 읽기/쓰기 10가지가 모두 허용된다. */
	private void assertAllAllowed(Long guardianId, Long patientId) {
		for (GuardianRecordType type : GuardianRecordType.values()) {
			for (AccessMode mode : AccessMode.values()) {
				assertAllowed(guardianId, patientId, type, mode);
			}
		}
	}

	// ===== 테스트 =====

	@Nested
	@DisplayName("공개 범위에 따른 판단")
	class ByAccess {

		/** 종류 5 × 단계 3 × 읽기/쓰기 2 = 30가지 */
		static Stream<Arguments> combinations() {
			Map<GuardianAccess, Map<AccessMode, Boolean>> table = Map.of(
					GuardianAccess.PRIVATE, Map.of(AccessMode.READ, false, AccessMode.WRITE, false),
					GuardianAccess.VIEW, Map.of(AccessMode.READ, true, AccessMode.WRITE, false),
					GuardianAccess.EDIT, Map.of(AccessMode.READ, true, AccessMode.WRITE, true));
			Stream.Builder<Arguments> builder = Stream.builder();
			for (GuardianRecordType type : GuardianRecordType.values()) {
				for (GuardianAccess access : GuardianAccess.values()) {
					for (AccessMode mode : AccessMode.values()) {
						builder.add(Arguments.of(type, access, mode, table.get(access).get(mode)));
					}
				}
			}
			return builder.build();
		}

		@ParameterizedTest(name = "{0} {1} + {2} → {3}")
		@MethodSource("combinations")
		@DisplayName("그 종류의 공개 범위로만 판단한다 (나머지 4종은 반대 값)")
		void combination(GuardianRecordType type, GuardianAccess access, AccessMode mode, boolean allowed) {
			link(patient1, guardian1);
			// 나머지 종류를 반대 값으로 두어, 다른 종류의 칸을 읽으면 결과가 달라지게 한다
			GuardianAccess rest = allowed ? GuardianAccess.PRIVATE : GuardianAccess.EDIT;
			setAccess(patient1, accessMap(type, access, rest));

			if (allowed) {
				assertAllowed(guardian1, patient1, type, mode);
			} else {
				assertDenied(guardian1, patient1, type, mode);
			}
		}

		@Test
		@DisplayName("처음 연결 - 공개 범위를 바꾸기 전에는 모두 거부된다 (Q8)")
		void privateByDefault() {
			link(patient1, guardian1);

			assertAllDenied(guardian1, patient1);
		}

		@Test
		@DisplayName("섞인 값 - 종류마다 자기 공개 범위대로 판단한다")
		void mixed() {
			link(patient1, guardian1);
			setAccess(patient1, Map.of(
					GuardianRecordType.MEAL, GuardianAccess.EDIT,
					GuardianRecordType.BOWEL, GuardianAccess.VIEW,
					GuardianRecordType.MEDICATION, GuardianAccess.PRIVATE,
					GuardianRecordType.WEIGHT, GuardianAccess.VIEW,
					GuardianRecordType.SLEEP, GuardianAccess.EDIT));

			assertAllowed(guardian1, patient1, GuardianRecordType.MEAL, AccessMode.READ);
			assertAllowed(guardian1, patient1, GuardianRecordType.MEAL, AccessMode.WRITE);
			assertAllowed(guardian1, patient1, GuardianRecordType.BOWEL, AccessMode.READ);
			assertDenied(guardian1, patient1, GuardianRecordType.BOWEL, AccessMode.WRITE);
			assertDenied(guardian1, patient1, GuardianRecordType.MEDICATION, AccessMode.READ);
			assertDenied(guardian1, patient1, GuardianRecordType.MEDICATION, AccessMode.WRITE);
			assertAllowed(guardian1, patient1, GuardianRecordType.WEIGHT, AccessMode.READ);
			assertDenied(guardian1, patient1, GuardianRecordType.WEIGHT, AccessMode.WRITE);
			assertAllowed(guardian1, patient1, GuardianRecordType.SLEEP, AccessMode.READ);
			assertAllowed(guardian1, patient1, GuardianRecordType.SLEEP, AccessMode.WRITE);
		}

		@Test
		@DisplayName("판단만 한다 - 확인해도 연결과 공개 범위는 그대로다")
		void noSideEffect() {
			link(patient1, guardian1);
			setAll(patient1, GuardianAccess.VIEW);

			assertAllowed(guardian1, patient1, GuardianRecordType.MEAL, AccessMode.READ);
			assertDenied(guardian1, patient1, GuardianRecordType.MEAL, AccessMode.WRITE);

			assertThat(linkRepository.count()).isEqualTo(1);
			assertThat(historyRepository.count()).isZero();
			var link = linkRepository.findByPatientId(patient1).orElseThrow();
			assertThat(link.getMealAccess()).isEqualTo(GuardianAccess.VIEW);
			assertThat(link.getSleepAccess()).isEqualTo(GuardianAccess.VIEW);
		}
	}

	@Nested
	@DisplayName("연결이 없으면 공개 범위와 상관없이 거부 (Q9)")
	class NotLinked {

		@BeforeEach
		void linkPatient1() {
			// 환자1은 보호자1과 연결되어 모두 EDIT다. 거부가 공개 범위 때문이 아님을 보이기 위해서다
			link(patient1, guardian1);
			setAll(patient1, GuardianAccess.EDIT);
		}

		@Test
		@DisplayName("기준 - 연결된 보호자는 모두 허용된다")
		void linkedGuardianAllowed() {
			assertAllAllowed(guardian1, patient1);
		}

		@Test
		@DisplayName("연결 안 된 보호자 - 다른 보호자의 환자에 접근하면 거부된다")
		void otherGuardian() {
			assertAllDenied(guardian2, patient1);
		}

		@Test
		@DisplayName("다른 환자 - 아무와도 연결 안 된 환자는 거부된다")
		void unlinkedPatient() {
			assertAllDenied(guardian1, patient3);
		}

		@Test
		@DisplayName("다른 환자 - 다른 보호자와 연결되어 모두 EDIT인 환자도 거부된다")
		void patientOfOtherGuardian() {
			link(patient2, guardian2);
			setAll(patient2, GuardianAccess.EDIT);

			assertAllDenied(guardian1, patient2);
			assertAllAllowed(guardian2, patient2);
		}

		@Test
		@DisplayName("환자 2명 - 연결된 두 환자도 각자의 공개 범위로 판단한다")
		void twoPatients() {
			link(patient2, guardian1);
			// 환자2는 전부 PRIVATE 그대로

			assertAllAllowed(guardian1, patient1);
			assertAllDenied(guardian1, patient2);

			setAll(patient2, GuardianAccess.VIEW);
			setAll(patient1, GuardianAccess.PRIVATE);

			assertAllDenied(guardian1, patient1);
			for (GuardianRecordType type : GuardianRecordType.values()) {
				assertAllowed(guardian1, patient2, type, AccessMode.READ);
				assertDenied(guardian1, patient2, type, AccessMode.WRITE);
			}
		}

		@Test
		@DisplayName("없는 환자 id - 거부된다")
		void unknownPatient() {
			assertAllDenied(guardian1, Long.MAX_VALUE);
		}

		@Test
		@DisplayName("없는 보호자 id - 거부된다")
		void unknownGuardian() {
			assertAllDenied(Long.MAX_VALUE, patient1);
		}

		@Test
		@DisplayName("환자 본인 - 보호자 경로로 자기 기록에 접근하면 거부된다")
		void patientSelf() {
			assertAllDenied(patient1, patient1);
		}

		@Test
		@DisplayName("다른 환자가 호출 - 거부된다")
		void callerIsPatient() {
			assertAllDenied(patient2, patient1);
		}

		@Test
		@DisplayName("OTHER가 호출 - 거부된다")
		void callerIsOther() {
			assertAllDenied(other, patient1);
		}

		@Test
		@DisplayName("보호자 자기 id를 환자 자리에 - 거부된다")
		void guardianAsPatient() {
			assertAllDenied(guardian1, guardian1);
		}

		@Test
		@DisplayName("환자와 보호자 자리를 바꾸면 - 거부된다")
		void swapped() {
			assertAllDenied(patient1, guardian1);
		}
	}

	@Nested
	@DisplayName("해제와 재연결은 다음 요청부터 바로 적용된다")
	class Disconnect {

		@BeforeEach
		void linkPatient1() {
			link(patient1, guardian1);
			setAll(patient1, GuardianAccess.EDIT);
		}

		@Test
		@DisplayName("환자가 해제한 뒤 - 바로 거부된다")
		void byPatient() {
			assertAllAllowed(guardian1, patient1);

			linkService.disconnectMyGuardian(patient1);

			assertAllDenied(guardian1, patient1);
		}

		@Test
		@DisplayName("보호자가 해제한 뒤 - 바로 거부된다")
		void byGuardian() {
			assertAllAllowed(guardian1, patient1);

			linkService.disconnectPatient(guardian1, patient1);

			assertAllDenied(guardian1, patient1);
		}

		@Test
		@DisplayName("한 환자만 해제 - 다른 환자는 그대로 허용된다")
		void otherPatientKept() {
			link(patient2, guardian1);
			setAll(patient2, GuardianAccess.EDIT);

			linkService.disconnectPatient(guardian1, patient1);

			assertAllDenied(guardian1, patient1);
			assertAllAllowed(guardian1, patient2);
		}

		@Test
		@DisplayName("같은 보호자와 재연결 - 이전 공개 범위가 남지 않아 모두 거부된다 (Q8)")
		void reconnectSameGuardian() {
			linkService.disconnectMyGuardian(patient1);
			link(patient1, guardian1);

			assertAllDenied(guardian1, patient1);

			setAll(patient1, GuardianAccess.EDIT);

			assertAllAllowed(guardian1, patient1);
		}

		@Test
		@DisplayName("다른 보호자와 재연결 - 이전 보호자는 거부, 새 보호자는 PRIVATE부터 시작한다 (Q8)")
		void reconnectOtherGuardian() {
			linkService.disconnectMyGuardian(patient1);
			link(patient1, guardian2);

			assertAllDenied(guardian1, patient1);
			assertAllDenied(guardian2, patient1);

			setAll(patient1, GuardianAccess.EDIT);

			assertAllDenied(guardian1, patient1);
			assertAllAllowed(guardian2, patient1);
		}
	}

	@Nested
	@DisplayName("공개 범위를 바꾸면 다음 요청부터 바로 적용된다")
	class ChangeAccess {

		@BeforeEach
		void linkPatient1() {
			link(patient1, guardian1);
		}

		@Test
		@DisplayName("EDIT → VIEW - 쓰기는 바로 거부되고 읽기는 계속 된다")
		void editToView() {
			setAll(patient1, GuardianAccess.EDIT);
			assertAllAllowed(guardian1, patient1);

			setAll(patient1, GuardianAccess.VIEW);

			for (GuardianRecordType type : GuardianRecordType.values()) {
				assertAllowed(guardian1, patient1, type, AccessMode.READ);
				assertDenied(guardian1, patient1, type, AccessMode.WRITE);
			}
		}

		@Test
		@DisplayName("VIEW → PRIVATE - 읽기도 바로 거부된다")
		void viewToPrivate() {
			setAll(patient1, GuardianAccess.VIEW);
			for (GuardianRecordType type : GuardianRecordType.values()) {
				assertAllowed(guardian1, patient1, type, AccessMode.READ);
			}

			setAll(patient1, GuardianAccess.PRIVATE);

			assertAllDenied(guardian1, patient1);
		}

		@Test
		@DisplayName("EDIT → PRIVATE - 읽기와 쓰기 모두 바로 거부된다")
		void editToPrivate() {
			setAll(patient1, GuardianAccess.EDIT);
			assertAllAllowed(guardian1, patient1);

			setAll(patient1, GuardianAccess.PRIVATE);

			assertAllDenied(guardian1, patient1);
		}

		@Test
		@DisplayName("한 종류만 줄이기 - 그 종류만 거부되고 나머지는 그대로다")
		void reduceOneType() {
			setAll(patient1, GuardianAccess.EDIT);

			setAccess(patient1, accessMap(GuardianRecordType.BOWEL, GuardianAccess.PRIVATE, GuardianAccess.EDIT));

			assertDenied(guardian1, patient1, GuardianRecordType.BOWEL, AccessMode.READ);
			assertDenied(guardian1, patient1, GuardianRecordType.BOWEL, AccessMode.WRITE);
			for (GuardianRecordType type : GuardianRecordType.values()) {
				if (type != GuardianRecordType.BOWEL) {
					assertAllowed(guardian1, patient1, type, AccessMode.READ);
					assertAllowed(guardian1, patient1, type, AccessMode.WRITE);
				}
			}
		}

		@Test
		@DisplayName("넓히기 - PRIVATE → EDIT도 바로 허용된다")
		void widen() {
			assertAllDenied(guardian1, patient1);

			setAll(patient1, GuardianAccess.EDIT);

			assertAllAllowed(guardian1, patient1);
		}

		@Test
		@DisplayName("여러 번 바꾸기 - 마지막 값으로 판단한다")
		void changeRepeatedly() {
			setAll(patient1, GuardianAccess.EDIT);
			setAll(patient1, GuardianAccess.PRIVATE);
			setAll(patient1, GuardianAccess.VIEW);

			assertAllowed(guardian1, patient1, GuardianRecordType.MEDICATION, AccessMode.READ);
			assertDenied(guardian1, patient1, GuardianRecordType.MEDICATION, AccessMode.WRITE);

			setAll(patient1, GuardianAccess.EDIT);
			setAll(patient1, GuardianAccess.VIEW);
			setAll(patient1, GuardianAccess.PRIVATE);

			assertAllDenied(guardian1, patient1);
		}
	}
}
