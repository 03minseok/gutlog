package com.gutlog.domain.guardian.link.controller;

import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;
import com.gutlog.domain.guardian.link.repository.GuardianCodeAttemptRepository;
import com.gutlog.domain.guardian.link.repository.GuardianInviteCodeRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkHistoryRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.guardian.link.repository.GuardianShareConsentRepository;
import com.gutlog.domain.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 환자의 건강정보 공개 동의 통합 테스트 (G26, design.md 8장, Q18).
 * - 동의 기록: POST /api/my-guardian/consent, 조회는 GET /api/my-guardian의 consent
 * - 공개 범위 변경 시 동의 검사: PUT /api/my-guardian/access
 * 동의 시각을 확인하려고 서버의 Clock을 바꿀 수 있는 시계로 대신한다.
 * 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(GuardianConsentTest.MutableClockConfig.class)
class GuardianConsentTest {

	private static final String MY_GUARDIAN_URL = "/api/my-guardian";
	private static final String CONSENT_URL = "/api/my-guardian/consent";
	private static final String ACCESS_URL = "/api/my-guardian/access";
	private static final String PATIENTS_URL = "/api/guardian/patients";
	private static final String INVITE_URL = "/api/my-guardian/invite-code";
	private static final String VERSION = GuardianShareConsent.CURRENT_DOCUMENT_VERSION;
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 12, 0);

	private static final String MSG_LINK_NOT_FOUND = "연결 정보를 찾을 수 없습니다.";
	private static final String MSG_CONSENT_REQUIRED = "건강정보 공개에 동의한 뒤 기록을 공개할 수 있습니다.";
	private static final String MSG_DOCUMENT_OUTDATED = "동의 문서가 바뀌었습니다. 새 문서를 확인해 주세요.";
	private static final String MSG_VERSION_REQUIRED = "동의 문서 버전은 필수입니다.";
	private static final String MSG_BAD_REQUEST = "잘못된 요청입니다.";

	@Autowired MockMvc mockMvc;
	@Autowired MutableClock clock;
	@Autowired JdbcTemplate jdbc;
	@Autowired UserRepository userRepository;
	@Autowired GuardianInviteCodeRepository inviteCodeRepository;
	@Autowired GuardianLinkRepository linkRepository;
	@Autowired GuardianLinkHistoryRepository historyRepository;
	@Autowired GuardianCodeAttemptRepository attemptRepository;
	@Autowired GuardianShareConsentRepository consentRepository;

	private String patient1Token;
	private String patient2Token;
	private String guardian1Token;
	private String guardian2Token;
	private String otherToken;

	@TestConfiguration
	static class MutableClockConfig {
		@Bean
		@Primary
		MutableClock mutableClock() {
			return new MutableClock();
		}
	}

	/** 원하는 시각(서울)으로 옮길 수 있는 시계 */
	static class MutableClock extends Clock {
		private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
		private volatile Instant instant = Instant.now();

		void setTime(LocalDateTime time) {
			this.instant = time.atZone(SEOUL).toInstant();
		}

		@Override
		public ZoneId getZone() {
			return SEOUL;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return instant;
		}
	}

	@BeforeEach
	void setUp() throws Exception {
		clock.setTime(NOW);
		patient1Token = signupAndLogin("patient1", "환자1", "PATIENT");
		patient2Token = signupAndLogin("patient2", "환자2", "PATIENT");
		guardian1Token = signupAndLogin("guardian1", "보호자1", "GUARDIAN");
		guardian2Token = signupAndLogin("guardian2", "보호자2", "GUARDIAN");
		otherToken = signupAndLogin("other1", "기타", "OTHER");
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

	// ---------- 요청 도우미 ----------

	private String signupAndLogin(String username, String nickname, String role) throws Exception {
		String ibdType = role.equals("PATIENT") ? ", \"ibdType\": \"ULCERATIVE_COLITIS\"" : "";
		mockMvc.perform(post("/api/users/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"username": "%s", "password": "password123", "nickname": "%s", "role": "%s"%s}
								""".formatted(username, nickname, role, ibdType)))
				.andExpect(status().isOk());
		String body = mockMvc.perform(post("/api/users/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"username": "%s", "password": "password123"}
								""".formatted(username)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return "Bearer " + JsonPath.read(body, "$.data.accessToken");
	}

	/** 환자가 실제 API로 코드를 발급받고, 보호자가 그 코드로 연결한다. 동의는 하지 않는다. */
	private void link(String patientToken, String guardianToken) throws Exception {
		String body = mockMvc.perform(post(INVITE_URL).header("Authorization", patientToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String code = JsonPath.read(body, "$.data.code");
		mockMvc.perform(post(PATIENTS_URL)
						.header("Authorization", guardianToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"code": "%s"}
								""".formatted(code)))
				.andExpect(status().isOk());
	}

	private ResultActions agreeRaw(String token, String json) throws Exception {
		return mockMvc.perform(post(CONSENT_URL)
				.header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private ResultActions agree(String token, String version) throws Exception {
		return agreeRaw(token, """
				{"documentVersion": "%s"}
				""".formatted(version));
	}

	private ResultActions updateAccess(String token, Map<String, String> access) throws Exception {
		StringBuilder json = new StringBuilder("{");
		access.forEach((key, value) -> {
			if (json.length() > 1) {
				json.append(", ");
			}
			json.append('"').append(key).append("\": \"").append(value).append('"');
		});
		json.append('}');
		return mockMvc.perform(put(ACCESS_URL)
				.header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.toString()));
	}

	private ResultActions getMyGuardian(String token) throws Exception {
		return mockMvc.perform(get(MY_GUARDIAN_URL).header("Authorization", token));
	}

	private ResultActions getPatients(String token) throws Exception {
		return mockMvc.perform(get(PATIENTS_URL).header("Authorization", token));
	}

	private ResultActions disconnectMyGuardian(String token) throws Exception {
		return mockMvc.perform(delete(MY_GUARDIAN_URL).header("Authorization", token));
	}

	private ResultActions disconnectPatient(String token, Long patientId) throws Exception {
		return mockMvc.perform(delete(PATIENTS_URL + "/" + patientId).header("Authorization", token));
	}

	private Long id(String username) {
		return userRepository.findByUsername(username).orElseThrow().getId();
	}

	private static Map<String, String> access(String meal, String bowel, String medication, String weight, String sleep) {
		Map<String, String> map = new LinkedHashMap<>();
		map.put("meal", meal);
		map.put("bowel", bowel);
		map.put("medication", medication);
		map.put("weight", weight);
		map.put("sleep", sleep);
		return map;
	}

	private static Map<String, String> allOf(String level) {
		return access(level, level, level, level, level);
	}

	/** kind 하나만 level이고 나머지는 비공개 */
	private static Map<String, String> only(String kind, String level) {
		Map<String, String> map = allOf("PRIVATE");
		map.put(kind, level);
		return map;
	}

	// ---------- DB 확인 도우미 ----------

	/** 환자의 현재 연결이 가리키는 동의 id (동의가 없으면 null) */
	private Long linkedConsentId(String patient) {
		return jdbc.queryForObject("select consent_id from guardian_link where patient_id = ?", Long.class, id(patient));
	}

	/** 저장된 공개 범위 5개 */
	private Map<String, String> storedAccess(String patient) {
		Map<String, Object> row = jdbc.queryForMap(
				"select meal_access, bowel_access, medication_access, weight_access, sleep_access from guardian_link where patient_id = ?",
				id(patient));
		return access((String) row.get("MEAL_ACCESS"), (String) row.get("BOWEL_ACCESS"),
				(String) row.get("MEDICATION_ACCESS"), (String) row.get("WEIGHT_ACCESS"), (String) row.get("SLEEP_ACCESS"));
	}

	/** 동의 내역 한 줄: [patient_id, guardian_id, document_version, consented_at], id 순서 */
	private List<List<Object>> consentRows() {
		return jdbc.query(
				"select patient_id, guardian_id, document_version, consented_at from guardian_share_consent order by id",
				(rs, i) -> List.of(rs.getLong("patient_id"), rs.getLong("guardian_id"), rs.getString("document_version"),
						rs.getTimestamp("consented_at").toLocalDateTime()));
	}

	/** 기존 데이터처럼 동의 없이 공개 범위가 열린 연결을 만든다 (G26 이전 행) */
	private void openWithoutConsent(String patient, String level) {
		jdbc.update("update guardian_link set meal_access = ?, bowel_access = ?, medication_access = ?, weight_access = ?, sleep_access = ? where patient_id = ?",
				level, level, level, level, level, id(patient));
	}

	// ---------- 동의 기록 ----------

	@Nested
	@DisplayName("동의 기록 (POST /api/my-guardian/consent, design.md 8.2·8.3)")
	class Agree {

		@Test
		@DisplayName("연결 직후에는 동의가 없다 (consent null)")
		void noConsentRightAfterLink() throws Exception {
			link(patient1Token, guardian1Token);

			getMyGuardian(patient1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.guardianNickname").value("보호자1"))
					.andExpect(jsonPath("$.data.consent").value(nullValue()));
			assertThat(linkedConsentId("patient1")).isNull();
			assertThat(consentRows()).isEmpty();
		}

		@Test
		@DisplayName("동의하면 내역 한 줄(환자·보호자·버전·시각)이 생기고 연결이 그 동의를 가리킨다")
		void agreeRecordsConsent() throws Exception {
			link(patient1Token, guardian1Token);
			clock.setTime(NOW.plusMinutes(3));

			agree(patient1Token, VERSION)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andExpect(jsonPath("$.data.documentVersion").value(VERSION))
					.andExpect(jsonPath("$.data.consentedAt").value("2026-12-10T12:03:00"));

			assertThat(consentRows()).containsExactly(
					List.of(id("patient1"), id("guardian1"), VERSION, NOW.plusMinutes(3)));
			Long consentId = jdbc.queryForObject("select id from guardian_share_consent", Long.class);
			assertThat(linkedConsentId("patient1")).isEqualTo(consentId);
		}

		@Test
		@DisplayName("동의한 뒤 GET /api/my-guardian에 동의 버전과 시각이 보인다")
		void myGuardianShowsConsent() throws Exception {
			link(patient1Token, guardian1Token);
			agree(patient1Token, VERSION).andExpect(status().isOk());

			getMyGuardian(patient1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.consent.documentVersion").value(VERSION))
					.andExpect(jsonPath("$.data.consent.consentedAt").value("2026-12-10T12:00:00"));
		}

		@Test
		@DisplayName("같은 버전으로 다시 동의하면 새 줄 없이 처음 동의를 돌려준다")
		void agreeTwiceKeepsFirst() throws Exception {
			link(patient1Token, guardian1Token);
			agree(patient1Token, VERSION).andExpect(status().isOk());
			clock.setTime(NOW.plusMinutes(10));

			agree(patient1Token, VERSION)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.documentVersion").value(VERSION))
					.andExpect(jsonPath("$.data.consentedAt").value("2026-12-10T12:00:00"));

			assertThat(consentRows()).hasSize(1);
			assertThat(consentRows().getFirst().get(3)).isEqualTo(NOW);
		}

		@ParameterizedTest(name = "버전 \"{0}\"")
		@ValueSource(strings = {"2026-01-01", "2026-12-09", "v1", "2026-12-10 "})
		@DisplayName("현재 문서 버전과 다르면 400·G009이고 아무것도 저장하지 않는다")
		void outdatedVersion(String version) throws Exception {
			link(patient1Token, guardian1Token);

			agree(patient1Token, version)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.data").value(nullValue()))
					.andExpect(jsonPath("$.message").value(MSG_DOCUMENT_OUTDATED));

			assertThat(consentRows()).isEmpty();
			assertThat(linkedConsentId("patient1")).isNull();
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"{}", "{\"documentVersion\": null}", "{\"documentVersion\": \"\"}", "{\"documentVersion\": \"   \"}"})
		@DisplayName("버전이 빠지거나 비어 있으면 400이고 아무것도 저장하지 않는다")
		void missingVersion(String json) throws Exception {
			link(patient1Token, guardian1Token);

			agreeRaw(patient1Token, json)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_VERSION_REQUIRED));

			assertThat(consentRows()).isEmpty();
			assertThat(linkedConsentId("patient1")).isNull();
		}

		@Test
		@DisplayName("깨진 JSON은 400이다")
		void brokenJson() throws Exception {
			link(patient1Token, guardian1Token);

			agreeRaw(patient1Token, "{\"documentVersion\": ")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));

			assertThat(consentRows()).isEmpty();
		}

		@Test
		@DisplayName("연결이 없는 환자는 404·G001이다")
		void noLink() throws Exception {
			agree(patient1Token, VERSION)
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.data").value(nullValue()))
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));

			assertThat(consentRows()).isEmpty();
		}

		@Test
		@DisplayName("연결이 없으면 버전이 틀려도 404다 (연결 확인이 먼저, 8.3)")
		void noLinkBeforeVersion() throws Exception {
			agree(patient1Token, "2026-01-01")
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));
		}

		@Test
		@DisplayName("환자가 해제한 뒤에는 404다")
		void afterDisconnect() throws Exception {
			link(patient1Token, guardian1Token);
			disconnectMyGuardian(patient1Token).andExpect(status().isOk());

			agree(patient1Token, VERSION)
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));
			assertThat(consentRows()).isEmpty();
		}

		@Test
		@DisplayName("보호자가 부르면 404·G001이다 (보호자에게는 동의를 받지 않는다, Q18-2)")
		void guardianCannotAgree() throws Exception {
			link(patient1Token, guardian1Token);

			agree(guardian1Token, VERSION)
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));

			assertThat(consentRows()).isEmpty();
			assertThat(linkedConsentId("patient1")).isNull();
		}

		@Test
		@DisplayName("기타 계정이 부르면 404·G001이다")
		void otherCannotAgree() throws Exception {
			agree(otherToken, VERSION)
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));
			assertThat(consentRows()).isEmpty();
		}

		@Test
		@DisplayName("토큰이 없으면 401이다")
		void noToken() throws Exception {
			mockMvc.perform(post(CONSENT_URL).contentType(MediaType.APPLICATION_JSON)
							.content("{\"documentVersion\": \"%s\"}".formatted(VERSION)))
					.andExpect(status().isUnauthorized());
			assertThat(consentRows()).isEmpty();
		}

		@Test
		@DisplayName("한 보호자에게 연결된 두 환자의 동의는 서로 영향이 없다")
		void eachPatientOwnConsent() throws Exception {
			link(patient1Token, guardian1Token);
			link(patient2Token, guardian1Token);

			agree(patient1Token, VERSION).andExpect(status().isOk());

			getMyGuardian(patient2Token).andExpect(jsonPath("$.data.consent").value(nullValue()));
			assertThat(linkedConsentId("patient2")).isNull();
			assertThat(consentRows()).containsExactly(List.of(id("patient1"), id("guardian1"), VERSION, NOW));
		}
	}

	// ---------- 공개 범위 변경과 동의 ----------

	@Nested
	@DisplayName("공개 범위 변경 시 동의 검사 (PUT /api/my-guardian/access, design.md 8.4)")
	class AccessNeedsConsent {

		@ParameterizedTest(name = "{0} {1}")
		@CsvSource({
				"meal, VIEW", "meal, EDIT",
				"bowel, VIEW", "bowel, EDIT",
				"medication, VIEW", "medication, EDIT",
				"weight, VIEW", "weight, EDIT",
				"sleep, VIEW", "sleep, EDIT"
		})
		@DisplayName("동의 없이 한 종류라도 열면 409·G008이고 공개 범위는 그대로 비공개다")
		void openWithoutConsentIsRejected(String kind, String level) throws Exception {
			link(patient1Token, guardian1Token);

			updateAccess(patient1Token, only(kind, level))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.data").value(nullValue()))
					.andExpect(jsonPath("$.message").value(MSG_CONSENT_REQUIRED));

			assertThat(storedAccess("patient1")).isEqualTo(allOf("PRIVATE"));
			assertThat(consentRows()).isEmpty();
		}

		@Test
		@DisplayName("동의 없이 전부 비공개로 저장하는 것은 된다")
		void allPrivateWithoutConsent() throws Exception {
			link(patient1Token, guardian1Token);

			updateAccess(patient1Token, allOf("PRIVATE"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.meal").value("PRIVATE"));

			assertThat(storedAccess("patient1")).isEqualTo(allOf("PRIVATE"));
			assertThat(consentRows()).isEmpty();
		}

		@Test
		@DisplayName("409가 나면 보호자에게도 전부 비공개로 보인다")
		void guardianSeesPrivateAfterRejection() throws Exception {
			link(patient1Token, guardian1Token);
			updateAccess(patient1Token, allOf("EDIT")).andExpect(status().isConflict());

			getPatients(guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data[0].access.meal").value("PRIVATE"))
					.andExpect(jsonPath("$.data[0].access.bowel").value("PRIVATE"))
					.andExpect(jsonPath("$.data[0].access.medication").value("PRIVATE"))
					.andExpect(jsonPath("$.data[0].access.weight").value("PRIVATE"))
					.andExpect(jsonPath("$.data[0].access.sleep").value("PRIVATE"));
			mockMvc.perform(get(PATIENTS_URL + "/" + id("patient1") + "/record/meal")
							.param("from", "2026-12-10").param("to", "2026-12-10")
							.header("Authorization", guardian1Token))
					.andExpect(status().isNotFound());
		}

		@Test
		@DisplayName("동의한 뒤에는 열 수 있다")
		void openAfterConsent() throws Exception {
			link(patient1Token, guardian1Token);
			agree(patient1Token, VERSION).andExpect(status().isOk());

			Map<String, String> expected = access("VIEW", "EDIT", "PRIVATE", "VIEW", "EDIT");
			updateAccess(patient1Token, expected)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.bowel").value("EDIT"));

			assertThat(storedAccess("patient1")).isEqualTo(expected);
		}

		@Test
		@DisplayName("동의는 유지된다: 전부 비공개로 되돌렸다가 다시 열어도 동의를 다시 받지 않는다")
		void consentKeptAfterClosing() throws Exception {
			link(patient1Token, guardian1Token);
			agree(patient1Token, VERSION).andExpect(status().isOk());
			updateAccess(patient1Token, allOf("EDIT")).andExpect(status().isOk());
			updateAccess(patient1Token, allOf("PRIVATE")).andExpect(status().isOk());

			updateAccess(patient1Token, allOf("VIEW")).andExpect(status().isOk());

			assertThat(storedAccess("patient1")).isEqualTo(allOf("VIEW"));
			assertThat(consentRows()).hasSize(1);
			getMyGuardian(patient1Token).andExpect(jsonPath("$.data.consent.documentVersion").value(VERSION));
		}

		@Test
		@DisplayName("다른 환자의 동의로는 열 수 없다")
		void otherPatientsConsentDoesNotCount() throws Exception {
			link(patient1Token, guardian1Token);
			link(patient2Token, guardian1Token);
			agree(patient1Token, VERSION).andExpect(status().isOk());

			updateAccess(patient2Token, allOf("VIEW"))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.message").value(MSG_CONSENT_REQUIRED));

			assertThat(storedAccess("patient2")).isEqualTo(allOf("PRIVATE"));
			updateAccess(patient1Token, allOf("VIEW")).andExpect(status().isOk());
		}

		@Test
		@DisplayName("동의 없이 열려 있던 기존 연결(G26 이전 데이터)도 비공개가 아닌 값으로는 바꿀 수 없고, 전부 비공개로는 바꿀 수 있다")
		void legacyOpenLinkWithoutConsent() throws Exception {
			link(patient1Token, guardian1Token);
			openWithoutConsent("patient1", "EDIT");

			updateAccess(patient1Token, access("VIEW", "PRIVATE", "PRIVATE", "PRIVATE", "PRIVATE"))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.message").value(MSG_CONSENT_REQUIRED));
			assertThat(storedAccess("patient1")).isEqualTo(allOf("EDIT"));

			updateAccess(patient1Token, allOf("PRIVATE")).andExpect(status().isOk());
			assertThat(storedAccess("patient1")).isEqualTo(allOf("PRIVATE"));
		}

		@Test
		@DisplayName("입력 형식 오류(값 누락)는 동의 여부와 상관없이 400이다")
		void validationBeforeConsent() throws Exception {
			link(patient1Token, guardian1Token);

			mockMvc.perform(put(ACCESS_URL)
							.header("Authorization", patient1Token)
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"meal\": \"VIEW\"}"))
					.andExpect(status().isBadRequest());

			assertThat(storedAccess("patient1")).isEqualTo(allOf("PRIVATE"));
		}

		@Test
		@DisplayName("연결이 없으면 동의 검사 전에 404다")
		void noLinkIsNotFound() throws Exception {
			updateAccess(patient1Token, allOf("VIEW"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));
		}
	}

	// ---------- 해제·재연결 ----------

	@Nested
	@DisplayName("해제·재연결과 동의 (Q18-1: 재연결하면 다시 받는다, 내역은 남는다)")
	class Reconnect {

		@Test
		@DisplayName("환자가 해제해도 동의 내역은 남는다")
		void historyKeptAfterPatientDisconnect() throws Exception {
			link(patient1Token, guardian1Token);
			agree(patient1Token, VERSION).andExpect(status().isOk());

			disconnectMyGuardian(patient1Token).andExpect(status().isOk());

			assertThat(consentRows()).containsExactly(List.of(id("patient1"), id("guardian1"), VERSION, NOW));
		}

		@Test
		@DisplayName("환자가 해제하고 다시 연결하면 동의가 없고, 다시 동의해야 열 수 있다. 내역은 두 줄이다")
		void reconnectAfterPatientDisconnect() throws Exception {
			link(patient1Token, guardian1Token);
			agree(patient1Token, VERSION).andExpect(status().isOk());
			updateAccess(patient1Token, allOf("VIEW")).andExpect(status().isOk());
			disconnectMyGuardian(patient1Token).andExpect(status().isOk());

			clock.setTime(NOW.plusHours(1));
			link(patient1Token, guardian1Token);

			getMyGuardian(patient1Token).andExpect(jsonPath("$.data.consent").value(nullValue()));
			assertThat(linkedConsentId("patient1")).isNull();
			updateAccess(patient1Token, allOf("VIEW"))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.message").value(MSG_CONSENT_REQUIRED));

			agree(patient1Token, VERSION)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.consentedAt").value("2026-12-10T13:00:00"));
			updateAccess(patient1Token, allOf("VIEW")).andExpect(status().isOk());

			assertThat(consentRows()).containsExactly(
					List.of(id("patient1"), id("guardian1"), VERSION, NOW),
					List.of(id("patient1"), id("guardian1"), VERSION, NOW.plusHours(1)));
		}

		@Test
		@DisplayName("보호자가 해제하고 다시 연결해도 동의가 없다")
		void reconnectAfterGuardianDisconnect() throws Exception {
			link(patient1Token, guardian1Token);
			agree(patient1Token, VERSION).andExpect(status().isOk());
			disconnectPatient(guardian1Token, id("patient1")).andExpect(status().isOk());

			link(patient1Token, guardian1Token);

			assertThat(linkedConsentId("patient1")).isNull();
			updateAccess(patient1Token, only("meal", "VIEW")).andExpect(status().isConflict());
			assertThat(consentRows()).hasSize(1);
		}

		@Test
		@DisplayName("다른 보호자와 다시 연결하면 새로 동의해야 하고, 새 내역에는 새 보호자가 적힌다")
		void reconnectToAnotherGuardian() throws Exception {
			link(patient1Token, guardian1Token);
			agree(patient1Token, VERSION).andExpect(status().isOk());
			disconnectMyGuardian(patient1Token).andExpect(status().isOk());

			link(patient1Token, guardian2Token);
			updateAccess(patient1Token, allOf("VIEW")).andExpect(status().isConflict());
			agree(patient1Token, VERSION).andExpect(status().isOk());

			assertThat(consentRows()).containsExactly(
					List.of(id("patient1"), id("guardian1"), VERSION, NOW),
					List.of(id("patient1"), id("guardian2"), VERSION, NOW));
			updateAccess(patient1Token, allOf("VIEW")).andExpect(status().isOk());
		}
	}

	// ---------- 동시 요청 ----------

	@Nested
	@DisplayName("동시 요청 - 연결 행을 잠가 내역이 한 줄만 생기고, 해제와 겹쳐도 500이 없다 (design.md 8.3)")
	class Concurrent {

		private List<Integer> runConcurrently(List<Callable<ResultActions>> requests) throws Exception {
			ExecutorService pool = Executors.newFixedThreadPool(requests.size());
			CountDownLatch ready = new CountDownLatch(requests.size());
			CountDownLatch start = new CountDownLatch(1);
			try {
				List<Future<ResultActions>> futures = new ArrayList<>();
				for (Callable<ResultActions> request : requests) {
					futures.add(pool.submit(() -> {
						ready.countDown();
						start.await();
						return request.call();
					}));
				}
				ready.await();
				start.countDown();
				List<Integer> statuses = new ArrayList<>();
				for (Future<ResultActions> future : futures) {
					statuses.add(future.get(30, TimeUnit.SECONDS).andReturn().getResponse().getStatus());
				}
				return statuses;
			} finally {
				pool.shutdownNow();
			}
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("같은 환자가 동의를 동시에 5번 보내도 모두 200이고 내역은 한 줄이다")
		void agreeConcurrently() throws Exception {
			link(patient1Token, guardian1Token);

			List<Integer> statuses = runConcurrently(Collections.nCopies(5, () -> agree(patient1Token, VERSION)));

			assertThat(statuses).containsOnly(200);
			assertThat(consentRows()).hasSize(1);
			Long consentId = jdbc.queryForObject("select id from guardian_share_consent", Long.class);
			assertThat(linkedConsentId("patient1")).isEqualTo(consentId);
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("동의와 공개 범위 열기가 동시에 오면 열기는 200 또는 409이고, 409면 비공개 그대로다")
		void agreeAndOpenConcurrently() throws Exception {
			link(patient1Token, guardian1Token);

			List<Integer> statuses = runConcurrently(List.of(
					() -> agree(patient1Token, VERSION),
					() -> updateAccess(patient1Token, allOf("VIEW"))));

			assertThat(statuses.get(0)).isEqualTo(200);
			assertThat(statuses.get(1)).isIn(200, 409);
			assertThat(storedAccess("patient1")).isEqualTo(statuses.get(1) == 200 ? allOf("VIEW") : allOf("PRIVATE"));
			assertThat(consentRows()).hasSize(1);
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("동의와 환자의 연결 해제가 동시에 오면 해제는 200, 동의는 200 또는 404이고 500은 없다")
		void agreeAndPatientDisconnectConcurrently() throws Exception {
			link(patient1Token, guardian1Token);

			List<Integer> statuses = runConcurrently(List.of(
					() -> agree(patient1Token, VERSION),
					() -> disconnectMyGuardian(patient1Token)));

			assertAgreeRacedWithDisconnect(statuses);
		}

		@RepeatedTest(value = 5, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("동의와 보호자의 연결 해제가 동시에 오면 해제는 200, 동의는 200 또는 404이고 500은 없다")
		void agreeAndGuardianDisconnectConcurrently() throws Exception {
			link(patient1Token, guardian1Token);
			Long patientId = id("patient1");

			List<Integer> statuses = runConcurrently(List.of(
					() -> agree(patient1Token, VERSION),
					() -> disconnectPatient(guardian1Token, patientId)));

			assertAgreeRacedWithDisconnect(statuses);
		}

		/** statuses = [동의, 해제]. 해제는 항상 성공하고 연결은 사라진다. 동의가 먼저였으면 내역 한 줄이 남는다 (지우지 않는다) */
		private void assertAgreeRacedWithDisconnect(List<Integer> statuses) {
			assertThat(statuses.get(1)).isEqualTo(200);
			assertThat(statuses.get(0)).isIn(200, 404);
			assertThat(jdbc.queryForObject("select count(*) from guardian_link", Integer.class)).isZero();
			assertThat(consentRows()).hasSize(statuses.get(0) == 200 ? 1 : 0);
		}
	}
}
