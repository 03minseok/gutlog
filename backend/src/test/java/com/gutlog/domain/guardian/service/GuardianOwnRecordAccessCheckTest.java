package com.gutlog.domain.guardian.service;

import com.gutlog.domain.user.entity.IbdType;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.exception.BusinessException;
import com.gutlog.global.exception.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 보호자의 자기 기록 API 차단 판단 테스트 (G09, design.md 4.3, Q9, Q10).
 * GuardianAccessChecker.checkOwnRecordAccess를 실제 DB로 확인한다. HTTP 응답은 GuardianOwnRecordBlockTest에서 확인한다.
 * 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 */
@SpringBootTest
class GuardianOwnRecordAccessCheckTest {

	private static final String MSG_ACCESS_NOT_FOUND = "기록을 찾을 수 없습니다.";

	@Autowired GuardianAccessChecker checker;
	@Autowired UserRepository userRepository;
	@Autowired JdbcTemplate jdbc;

	@AfterEach
	void cleanUp() {
		userRepository.deleteAllInBatch();
	}

	private Long saveUser(String username, Role role) {
		IbdType ibdType = role == Role.PATIENT ? IbdType.CROHNS_DISEASE : null;
		return userRepository.save(User.create(username, "ENCODED", username, role, ibdType)).getId();
	}

	private void makeAdmin(Long userId) {
		jdbc.update("update users set authority = 'ADMIN' where id = ?", userId);
	}

	private void assertBlocked(Long userId) {
		assertThatThrownBy(() -> checker.checkOwnRecordAccess(userId))
				.isInstanceOfSatisfying(BusinessException.class, e -> {
					assertThat(e.getErrorCode()).isEqualTo(ErrorCode.GUARDIAN_ACCESS_NOT_FOUND);
					assertThat(e.getErrorCode().getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(e.getErrorCode().getMessage()).isEqualTo(MSG_ACCESS_NOT_FOUND);
				});
	}

	@Test
	@DisplayName("보호자는 GUARDIAN_ACCESS_NOT_FOUND(404)로 막힌다")
	void guardianBlocked() {
		assertBlocked(saveUser("ownguard", Role.GUARDIAN));
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(value = Role.class, names = {"PATIENT", "OTHER"})
	@DisplayName("환자·기타는 통과한다")
	void patientAndOtherPass(Role role) {
		Long userId = saveUser("ownuser", role);

		assertThatCode(() -> checker.checkOwnRecordAccess(userId)).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("ADMIN 권한이어도 역할이 보호자면 막힌다 (권한과 역할은 별개)")
	void adminGuardianBlocked() {
		Long userId = saveUser("ownadmin", Role.GUARDIAN);
		makeAdmin(userId);

		assertBlocked(userId);
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(value = Role.class, names = {"PATIENT", "OTHER"})
	@DisplayName("ADMIN 권한인 환자·기타는 통과한다")
	void adminNotGuardianPass(Role role) {
		Long userId = saveUser("ownadmin", role);
		makeAdmin(userId);

		assertThatCode(() -> checker.checkOwnRecordAccess(userId)).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("없는 사용자는 통과시켜 기존 동작을 그대로 둔다")
	void missingUserPasses() {
		Long deletedId = saveUser("ownghost", Role.GUARDIAN);
		userRepository.deleteById(deletedId);

		assertThatCode(() -> checker.checkOwnRecordAccess(deletedId)).doesNotThrowAnyException();
		assertThatCode(() -> checker.checkOwnRecordAccess(Long.MAX_VALUE)).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("부를 때마다 DB의 역할을 읽는다 (DB에서 역할이 바뀌면 다음 호출부터 적용)")
	void readsRoleEveryCall() {
		Long userId = saveUser("ownflip", Role.GUARDIAN);
		assertBlocked(userId);

		jdbc.update("update users set role = 'OTHER' where id = ?", userId);
		assertThatCode(() -> checker.checkOwnRecordAccess(userId)).doesNotThrowAnyException();

		jdbc.update("update users set role = 'GUARDIAN' where id = ?", userId);
		assertBlocked(userId);
	}

	@Test
	@DisplayName("판단만 하고 사용자 행을 바꾸지 않는다")
	void doesNotChangeUser() {
		Long guardianId = saveUser("ownguard", Role.GUARDIAN);
		Long patientId = saveUser("ownpatient", Role.PATIENT);
		var before = jdbc.queryForList("select * from users order by id");

		try {
			checker.checkOwnRecordAccess(guardianId);
		} catch (BusinessException ignored) {
			// 거부 여부는 다른 테스트에서 확인한다
		}
		checker.checkOwnRecordAccess(patientId);

		assertThat(jdbc.queryForList("select * from users order by id")).isEqualTo(before);
	}
}
