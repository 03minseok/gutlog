package com.gutlog.domain.guardian.link.controller;

import com.gutlog.domain.guardian.link.entity.GuardianLink;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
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
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 환자의 기록 종류별 공개 범위 조회·변경 통합 테스트 (G06, design.md 3.1, Q8).
 * 조회는 기존 GET /api/my-guardian·GET /api/guardian/patients의 access로 확인한다.
 * 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GuardianAccessTest {

	private static final String MY_GUARDIAN_URL = "/api/my-guardian";
	private static final String ACCESS_URL = "/api/my-guardian/access";
	private static final String PATIENTS_URL = "/api/guardian/patients";
	private static final String INVITE_URL = "/api/my-guardian/invite-code";

	private static final String MSG_LINK_NOT_FOUND = "연결 정보를 찾을 수 없습니다.";
	private static final String MSG_BAD_REQUEST = "잘못된 요청입니다.";

	private static final List<String> KINDS = List.of("meal", "bowel", "medication", "weight", "sleep");

	@Autowired MockMvc mockMvc;
	@Autowired UserRepository userRepository;
	@Autowired GuardianInviteCodeRepository inviteCodeRepository;
	@Autowired GuardianLinkRepository linkRepository;
	@Autowired GuardianLinkHistoryRepository historyRepository;
	@Autowired GuardianShareConsentRepository consentRepository;
	@Autowired GuardianCodeAttemptRepository attemptRepository;

	private String patient1Token;
	private String patient2Token;
	private String guardian1Token;
	private String guardian2Token;
	private String otherToken;

	@BeforeEach
	void setUp() throws Exception {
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

	/** 환자가 실제 API로 코드를 발급받고, 보호자가 그 코드로 연결한다. */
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
		// 공개 범위를 열 수 있도록 환자가 건강정보 공개에 동의한다 (G26, design.md 8장)
		mockMvc.perform(post("/api/my-guardian/consent")
						.header("Authorization", patientToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"documentVersion": "%s"}
								""".formatted(GuardianShareConsent.CURRENT_DOCUMENT_VERSION)))
				.andExpect(status().isOk());
	}

	private ResultActions updateAccess(String token, String json) throws Exception {
		return mockMvc.perform(put(ACCESS_URL)
				.header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private ResultActions updateAccess(String token, Map<String, String> access) throws Exception {
		return updateAccess(token, toJson(access));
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

	/** 5종의 공개 범위를 순서대로 받아 요청 본문 모양의 Map으로 만든다. */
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

	private static String toJson(Map<String, String> access) {
		StringBuilder sb = new StringBuilder("{");
		access.forEach((key, value) -> {
			if (sb.length() > 1) {
				sb.append(", ");
			}
			sb.append('"').append(key).append("\": ");
			sb.append(value == null ? "null" : "\"" + value + "\"");
		});
		return sb.append('}').toString();
	}

	/** prefix(예: "$.data", "$.data.access")에 있는 공개 범위 5개가 expected와 같은지 확인한다. */
	private void expectAccess(ResultActions result, String prefix, Map<String, String> expected) throws Exception {
		for (Map.Entry<String, String> entry : expected.entrySet()) {
			result.andExpect(jsonPath(prefix + "." + entry.getKey()).value(entry.getValue()));
		}
	}

	/** DB에 저장된 환자의 공개 범위 */
	private Map<String, String> storedAccess(String patient) {
		GuardianLink link = linkRepository.findByPatientId(id(patient)).orElseThrow();
		return access(link.getMealAccess().name(), link.getBowelAccess().name(),
				link.getMedicationAccess().name(), link.getWeightAccess().name(), link.getSleepAccess().name());
	}

	@Nested
	@DisplayName("변경과 조회 - 5종 × 3단계를 바꾸고 다시 조회한다 (3.1)")
	class UpdateAndLookup {

		@ParameterizedTest(name = "{0} → {1}")
		@CsvSource({
				"meal, PRIVATE", "meal, VIEW", "meal, EDIT",
				"bowel, PRIVATE", "bowel, VIEW", "bowel, EDIT",
				"medication, PRIVATE", "medication, VIEW", "medication, EDIT",
				"weight, PRIVATE", "weight, VIEW", "weight, EDIT",
				"sleep, PRIVATE", "sleep, VIEW", "sleep, EDIT"
		})
		@DisplayName("한 종류만 다른 값으로 바꿔도 그 종류에만 들어가고, 응답·환자 조회·보호자 조회가 모두 같다")
		void eachKindEachLevel(String kind, String level) throws Exception {
			link(patient1Token, guardian1Token);
			// 나머지 4종은 바꿀 값과 다른 값으로 둬서, 값이 다른 종류에 잘못 들어가면 드러나게 한다.
			String others = level.equals("PRIVATE") ? "EDIT" : "PRIVATE";
			Map<String, String> expected = allOf(others);
			expected.put(kind, level);

			ResultActions result = updateAccess(patient1Token, expected)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true));
			expectAccess(result, "$.data", expected);

			expectAccess(getMyGuardian(patient1Token).andExpect(status().isOk()), "$.data.access", expected);
			expectAccess(getPatients(guardian1Token).andExpect(status().isOk()), "$.data[0].access", expected);
			assertThat(storedAccess("patient1")).isEqualTo(expected);
		}

		@Test
		@DisplayName("5종을 서로 다른 값으로 한 번에 바꾼다")
		void mixed() throws Exception {
			link(patient1Token, guardian1Token);
			Map<String, String> expected = access("PRIVATE", "VIEW", "EDIT", "VIEW", "EDIT");

			expectAccess(updateAccess(patient1Token, expected).andExpect(status().isOk()), "$.data", expected);
			expectAccess(getMyGuardian(patient1Token), "$.data.access", expected);
			expectAccess(getPatients(guardian1Token), "$.data[0].access", expected);
		}

		@Test
		@DisplayName("여러 번 바꾸면 마지막 요청의 값으로 전부 교체된다")
		void replaceAll() throws Exception {
			link(patient1Token, guardian1Token);
			updateAccess(patient1Token, allOf("EDIT")).andExpect(status().isOk());
			updateAccess(patient1Token, access("VIEW", "PRIVATE", "VIEW", "PRIVATE", "VIEW")).andExpect(status().isOk());

			Map<String, String> expected = access("PRIVATE", "EDIT", "PRIVATE", "VIEW", "PRIVATE");
			updateAccess(patient1Token, expected).andExpect(status().isOk());

			expectAccess(getMyGuardian(patient1Token), "$.data.access", expected);
			assertThat(storedAccess("patient1")).isEqualTo(expected);
		}

		@Test
		@DisplayName("같은 값으로 다시 보내도 200이고 값은 그대로다")
		void sameValues() throws Exception {
			link(patient1Token, guardian1Token);
			Map<String, String> expected = access("VIEW", "VIEW", "EDIT", "PRIVATE", "VIEW");
			updateAccess(patient1Token, expected).andExpect(status().isOk());

			expectAccess(updateAccess(patient1Token, expected).andExpect(status().isOk()), "$.data", expected);
			assertThat(storedAccess("patient1")).isEqualTo(expected);
		}

		@Test
		@DisplayName("다른 환자의 공개 범위는 바뀌지 않는다 (같은 보호자에 연결된 경우 포함)")
		void otherPatientUntouched() throws Exception {
			link(patient1Token, guardian1Token);
			link(patient2Token, guardian1Token);

			updateAccess(patient1Token, allOf("EDIT")).andExpect(status().isOk());

			assertThat(storedAccess("patient2")).isEqualTo(allOf("PRIVATE"));
			expectAccess(getMyGuardian(patient2Token), "$.data.access", allOf("PRIVATE"));
			getPatients(guardian1Token)
					.andExpect(jsonPath("$.data", hasSize(2)))
					.andExpect(jsonPath("$.data[0].patientId").value(id("patient1")))
					.andExpect(jsonPath("$.data[0].access.meal").value("EDIT"))
					.andExpect(jsonPath("$.data[1].patientId").value(id("patient2")))
					.andExpect(jsonPath("$.data[1].access.meal").value("PRIVATE"));
		}

		@Test
		@DisplayName("공개 범위를 바꿔도 연결 시각과 보호자는 그대로다")
		void connectionUntouched() throws Exception {
			link(patient1Token, guardian1Token);
			String before = getMyGuardian(patient1Token).andReturn().getResponse().getContentAsString();
			String connectedAt = JsonPath.read(before, "$.data.connectedAt");

			updateAccess(patient1Token, allOf("VIEW")).andExpect(status().isOk());

			getMyGuardian(patient1Token)
					.andExpect(jsonPath("$.data.guardianNickname").value("보호자1"))
					.andExpect(jsonPath("$.data.connectedAt").value(connectedAt));
		}
	}

	@Nested
	@DisplayName("거부 - 연결이 없거나 역할이 맞지 않으면 404, 토큰이 없으면 401 (3.1)")
	class Reject {

		@Test
		@DisplayName("보호자와 연결되지 않은 환자의 변경은 404다")
		void patientNotLinked() throws Exception {
			updateAccess(patient1Token, allOf("VIEW"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));

			getMyGuardian(patient1Token).andExpect(jsonPath("$.data").value(nullValue()));
			assertThat(linkRepository.count()).isZero();
		}

		@Test
		@DisplayName("다른 환자만 연결되어 있어도, 연결되지 않은 환자의 변경은 404이고 남의 공개 범위는 그대로다")
		void otherPatientLinked() throws Exception {
			link(patient1Token, guardian1Token);

			updateAccess(patient2Token, allOf("EDIT"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));

			assertThat(storedAccess("patient1")).isEqualTo(allOf("PRIVATE"));
		}

		@Test
		@DisplayName("환자가 해제한 뒤의 변경은 404다")
		void afterPatientDisconnect() throws Exception {
			link(patient1Token, guardian1Token);
			disconnectMyGuardian(patient1Token).andExpect(status().isOk());

			updateAccess(patient1Token, allOf("VIEW"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));
		}

		@Test
		@DisplayName("보호자가 해제한 뒤의 변경은 404다")
		void afterGuardianDisconnect() throws Exception {
			link(patient1Token, guardian1Token);
			disconnectPatient(guardian1Token, id("patient1")).andExpect(status().isOk());

			updateAccess(patient1Token, allOf("VIEW"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));
		}

		@Test
		@DisplayName("연결된 보호자가 부르면 404이고 환자의 공개 범위는 그대로다")
		void linkedGuardian() throws Exception {
			link(patient1Token, guardian1Token);

			updateAccess(guardian1Token, allOf("EDIT"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));

			assertThat(storedAccess("patient1")).isEqualTo(allOf("PRIVATE"));
		}

		@Test
		@DisplayName("연결되지 않은 보호자·OTHER가 부르면 404다")
		void nonPatient() throws Exception {
			link(patient1Token, guardian1Token);

			for (String token : List.of(guardian2Token, otherToken)) {
				updateAccess(token, allOf("EDIT"))
						.andExpect(status().isNotFound())
						.andExpect(jsonPath("$.message").value(MSG_LINK_NOT_FOUND));
			}
			assertThat(storedAccess("patient1")).isEqualTo(allOf("PRIVATE"));
		}

		@Test
		@DisplayName("토큰이 없으면 401이다")
		void noToken() throws Exception {
			mockMvc.perform(put(ACCESS_URL)
							.contentType(MediaType.APPLICATION_JSON)
							.content(toJson(allOf("VIEW"))))
					.andExpect(status().isUnauthorized());
		}
	}

	@Nested
	@DisplayName("입력 오류 - 400이고 저장된 값은 그대로다")
	class Validation {

		private static final Map<String, String> SAVED = Map.of(
				"meal", "VIEW", "bowel", "EDIT", "medication", "VIEW", "weight", "EDIT", "sleep", "VIEW");

		@BeforeEach
		void linkAndSave() throws Exception {
			link(patient1Token, guardian1Token);
			updateAccess(patient1Token, access("VIEW", "EDIT", "VIEW", "EDIT", "VIEW")).andExpect(status().isOk());
		}

		private void expectUnchanged() {
			assertThat(storedAccess("patient1")).isEqualTo(SAVED);
		}

		@ParameterizedTest(name = "{0} 누락")
		@CsvSource({
				"meal, 식사 공개 범위는 필수입니다.",
				"bowel, 배변 공개 범위는 필수입니다.",
				"medication, 복약 공개 범위는 필수입니다.",
				"weight, 체중 공개 범위는 필수입니다.",
				"sleep, 수면 공개 범위는 필수입니다."
		})
		@DisplayName("한 종류라도 빠지면 400이고 그 종류의 안내 문구가 온다")
		void missingField(String kind, String message) throws Exception {
			Map<String, String> body = allOf("EDIT");
			body.remove(kind);

			updateAccess(patient1Token, body)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false))
					.andExpect(jsonPath("$.message").value(message));
			expectUnchanged();
		}

		@ParameterizedTest(name = "{0}: null")
		@ValueSource(strings = {"meal", "bowel", "medication", "weight", "sleep"})
		@DisplayName("값이 null이면 400이다")
		void nullField(String kind) throws Exception {
			Map<String, String> body = allOf("EDIT");
			body.put(kind, null);

			updateAccess(patient1Token, body)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false));
			expectUnchanged();
		}

		@ParameterizedTest(name = "\"{0}\"")
		@ValueSource(strings = {"ADMIN", "view", "Edit", "HIDDEN", ""})
		@DisplayName("PRIVATE·VIEW·EDIT가 아닌 값은 400이다")
		void invalidValue(String value) throws Exception {
			for (String kind : KINDS) {
				Map<String, String> body = allOf("EDIT");
				body.put(kind, value);

				updateAccess(patient1Token, body)
						.andExpect(status().isBadRequest())
						.andExpect(jsonPath("$.success").value(false));
			}
			expectUnchanged();
		}

		@Test
		@DisplayName("빈 객체는 400이다")
		void emptyObject() throws Exception {
			updateAccess(patient1Token, "{}")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.success").value(false));
			expectUnchanged();
		}

		@Test
		@DisplayName("본문이 없거나 JSON 형식이 아니면 400이다")
		void unreadableBody() throws Exception {
			mockMvc.perform(put(ACCESS_URL).header("Authorization", patient1Token)
							.contentType(MediaType.APPLICATION_JSON))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			updateAccess(patient1Token, "{\"meal\": \"VIEW\",")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			expectUnchanged();
		}

		@Test
		@DisplayName("값이 배열이면 400이다 (숫자는 enum 순번으로 읽혀 기존 API와 같이 받는다 — G06 결정)")
		void wrongType() throws Exception {
			updateAccess(patient1Token, """
					{"meal": ["VIEW"], "bowel": "VIEW", "medication": "VIEW", "weight": "VIEW", "sleep": "VIEW"}
					""")
					.andExpect(status().isBadRequest());
			expectUnchanged();
		}
	}

	@Nested
	@DisplayName("기본값과 재연결 - 연결·재연결하면 전부 PRIVATE다 (Q8)")
	class DefaultAndReconnect {

		@Test
		@DisplayName("처음 연결하면 5종 모두 PRIVATE다")
		void defaultPrivate() throws Exception {
			link(patient1Token, guardian1Token);

			expectAccess(getMyGuardian(patient1Token), "$.data.access", allOf("PRIVATE"));
			expectAccess(getPatients(guardian1Token), "$.data[0].access", allOf("PRIVATE"));
			assertThat(storedAccess("patient1")).isEqualTo(allOf("PRIVATE"));
		}

		@Test
		@DisplayName("환자가 해제한 뒤 같은 보호자와 다시 연결하면 전부 PRIVATE다")
		void reconnectSameAfterPatientDisconnect() throws Exception {
			link(patient1Token, guardian1Token);
			updateAccess(patient1Token, allOf("EDIT")).andExpect(status().isOk());
			disconnectMyGuardian(patient1Token).andExpect(status().isOk());

			link(patient1Token, guardian1Token);

			expectAccess(getMyGuardian(patient1Token), "$.data.access", allOf("PRIVATE"));
			expectAccess(getPatients(guardian1Token), "$.data[0].access", allOf("PRIVATE"));
		}

		@Test
		@DisplayName("보호자가 해제한 뒤 같은 보호자와 다시 연결하면 전부 PRIVATE다")
		void reconnectSameAfterGuardianDisconnect() throws Exception {
			link(patient1Token, guardian1Token);
			updateAccess(patient1Token, access("VIEW", "EDIT", "VIEW", "EDIT", "VIEW")).andExpect(status().isOk());
			disconnectPatient(guardian1Token, id("patient1")).andExpect(status().isOk());

			link(patient1Token, guardian1Token);

			expectAccess(getMyGuardian(patient1Token), "$.data.access", allOf("PRIVATE"));
			expectAccess(getPatients(guardian1Token), "$.data[0].access", allOf("PRIVATE"));
		}

		@Test
		@DisplayName("해제한 뒤 다른 보호자와 연결해도 전부 PRIVATE다")
		void reconnectOtherGuardian() throws Exception {
			link(patient1Token, guardian1Token);
			updateAccess(patient1Token, allOf("VIEW")).andExpect(status().isOk());
			disconnectMyGuardian(patient1Token).andExpect(status().isOk());

			link(patient1Token, guardian2Token);

			expectAccess(getMyGuardian(patient1Token), "$.data.access", allOf("PRIVATE"));
			expectAccess(getPatients(guardian2Token), "$.data[0].access", allOf("PRIVATE"));
			getPatients(guardian1Token).andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("재연결한 뒤에는 다시 바꿀 수 있다")
		void updateAfterReconnect() throws Exception {
			link(patient1Token, guardian1Token);
			updateAccess(patient1Token, allOf("EDIT")).andExpect(status().isOk());
			disconnectMyGuardian(patient1Token).andExpect(status().isOk());
			link(patient1Token, guardian1Token);

			Map<String, String> expected = access("VIEW", "PRIVATE", "EDIT", "PRIVATE", "VIEW");
			updateAccess(patient1Token, expected).andExpect(status().isOk());

			expectAccess(getPatients(guardian1Token), "$.data[0].access", expected);
		}
	}

	@Nested
	@DisplayName("변경과 해제 동시 요청 - 연결 행을 잠가 500이 나지 않는다 (G06 결정)")
	class Concurrent {

		/** 요청을 한꺼번에 보내고 상태 코드를 모은다. */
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
		@DisplayName("환자의 변경과 보호자의 해제가 동시에 오면 해제는 200, 변경은 200 또는 404다")
		void updateAndGuardianDisconnect() throws Exception {
			link(patient1Token, guardian1Token);
			Long patientId = id("patient1");

			List<Integer> statuses = runConcurrently(List.of(
					() -> updateAccess(patient1Token, allOf("EDIT")),
					() -> disconnectPatient(guardian1Token, patientId)));

			assertThat(statuses.get(0)).isIn(200, 404);
			assertThat(statuses.get(1)).isEqualTo(200);
			assertThat(linkRepository.findByPatientId(patientId)).isEmpty();
			assertThat(historyRepository.count()).isEqualTo(1);
		}

		@RepeatedTest(value = 3, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("환자가 변경과 해제를 동시에 보내면 해제는 200, 변경은 200 또는 404다")
		void updateAndPatientDisconnect() throws Exception {
			link(patient1Token, guardian1Token);
			Long patientId = id("patient1");

			List<Integer> statuses = runConcurrently(List.of(
					() -> updateAccess(patient1Token, allOf("VIEW")),
					() -> disconnectMyGuardian(patient1Token)));

			assertThat(statuses.get(0)).isIn(200, 404);
			assertThat(statuses.get(1)).isEqualTo(200);
			assertThat(linkRepository.findByPatientId(patientId)).isEmpty();
			assertThat(historyRepository.count()).isEqualTo(1);
		}

		@RepeatedTest(value = 3, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("변경 두 개가 동시에 오면 둘 다 200이고 둘 중 하나의 값이 5종 그대로 남는다")
		void twoUpdates() throws Exception {
			link(patient1Token, guardian1Token);
			Map<String, String> first = allOf("VIEW");
			Map<String, String> second = allOf("EDIT");

			List<Integer> statuses = runConcurrently(List.of(
					() -> updateAccess(patient1Token, first),
					() -> updateAccess(patient1Token, second)));

			assertThat(statuses).containsExactly(200, 200);
			assertThat(storedAccess("patient1")).isIn(first, second);
		}
	}
}
