package com.gutlog.domain.guardian.sleep.controller;

import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;
import com.gutlog.domain.guardian.link.repository.GuardianCodeAttemptRepository;
import com.gutlog.domain.guardian.link.repository.GuardianInviteCodeRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkHistoryRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.guardian.link.repository.GuardianShareConsentRepository;
import com.gutlog.domain.record.sleep.repository.SleepRecordRepository;
import com.gutlog.domain.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 보호자의 환자 수면 기록 API 통합 테스트 (G12, design.md 3.3, 4.3, 4.4, Q9, Q13, Q14).
 *
 * - G11(GuardianBowelTest)과 같은 구조다. 연결·공개 범위 변경·해제는 이미 구현된 실제 API로 한다.
 * - 환자1은 보호자1과 연결되어 있다. 보호자1은 환자2와도 연결되어 있어서(보호자당 2명),
 *   환자1의 경로로 환자2의 기록이 있는 날짜를 건드리는 경우를 확인할 수 있다. 보호자2는 아무와도 연결되지 않았다.
 * - 수면은 날짜(일어난 날)당 한 줄이고 PUT은 등록·수정 겸용이다. 덮어쓰기도 저장이라 작성자가 바뀐다. (4.4, Q13)
 * - 막혔는지는 응답(404, G007 문구, data null)과 sleep_record 스냅숏이 그대로인지로 확인한다.
 * - 요청 형식 오류는 권한 검사보다 먼저 400이 난다. (G10 결정: A안)
 *   미래 날짜·from > to·없는 날짜는 서비스 안의 판단이라 권한 검사가 먼저 돌아, 권한이 없으면 404·G007이다.
 * - 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 * - "오늘"은 서버의 Clock 기준이다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GuardianSleepTest {

	private static final String MSG_ACCESS_NOT_FOUND = "기록을 찾을 수 없습니다.";
	private static final String MSG_SLEEP_NOT_FOUND = "수면 기록을 찾을 수 없습니다.";
	private static final String MSG_BAD_REQUEST = "잘못된 요청입니다.";
	private static final String MSG_INVALID_DATE_RANGE = "날짜 범위가 올바르지 않습니다.";
	private static final String MSG_FUTURE_DATE = "미래 날짜에는 기록할 수 없습니다.";

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;
	@Autowired Clock clock;

	@Autowired UserRepository userRepository;
	@Autowired GuardianInviteCodeRepository inviteCodeRepository;
	@Autowired GuardianLinkRepository linkRepository;
	@Autowired GuardianLinkHistoryRepository historyRepository;
	@Autowired GuardianShareConsentRepository consentRepository;
	@Autowired GuardianCodeAttemptRepository attemptRepository;
	@Autowired SleepRecordRepository sleepRecordRepository;

	private LocalDate today;

	private String patient1Token;
	private String patient2Token;
	private String guardian1Token;
	private String guardian2Token;
	private String otherToken;

	private long patient1;
	private long patient2;
	private long guardian1;

	/** 보호자의 수면 API 3개. 환자1은 오늘 420분, 환자2는 오늘 480분 기록이 있다. write는 EDIT가 있어야 하는 요청인지다 */
	enum Endpoint {
		LIST("기간 조회", false, (t, path) -> get(path).param("from", t.today.toString()).param("to", t.today.toString())),
		SAVE("등록·수정", true, (t, path) -> put(path + "/" + t.today).contentType(MediaType.APPLICATION_JSON)
				.content(sleepJson("450"))),
		DELETE("삭제", true, (t, path) -> delete(path + "/" + t.today));

		final String label;
		final boolean write;
		final BiFunction<GuardianSleepTest, String, MockHttpServletRequestBuilder> builder;

		Endpoint(String label, boolean write, BiFunction<GuardianSleepTest, String, MockHttpServletRequestBuilder> builder) {
			this.label = label;
			this.write = write;
			this.builder = builder;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	@BeforeEach
	void setUp() throws Exception {
		today = LocalDate.now(clock);
		patient1Token = signupAndLogin("patient1", "환자1", "PATIENT");
		patient2Token = signupAndLogin("patient2", "환자2", "PATIENT");
		guardian1Token = signupAndLogin("guardian1", "보호자1", "GUARDIAN");
		guardian2Token = signupAndLogin("guardian2", "보호자2", "GUARDIAN");
		otherToken = signupAndLogin("other1", "기타", "OTHER");
		patient1 = id("patient1");
		patient2 = id("patient2");
		guardian1 = id("guardian1");

		link(patient1Token, guardian1Token);
		link(patient2Token, guardian1Token);

		patientSave(today, "420", patient1Token).andExpect(status().isOk());
		patientSave(today, "480", patient2Token).andExpect(status().isOk());
	}

	@AfterEach
	void cleanUp() {
		sleepRecordRepository.deleteAllInBatch();
		inviteCodeRepository.deleteAllInBatch();
		linkRepository.deleteAllInBatch();
		consentRepository.deleteAllInBatch();
		historyRepository.deleteAllInBatch();
		attemptRepository.deleteAllInBatch();
		userRepository.deleteAllInBatch();
	}

	// ===== 준비 도우미 =====

	private String signupAndLogin(String username, String nickname, String role) throws Exception {
		String ibdType = role.equals("PATIENT") ? ", \"ibdType\": \"ULCERATIVE_COLITIS\"" : "";
		mockMvc.perform(post("/api/users/signup").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123", "nickname": "%s", "role": "%s"%s}
						""".formatted(username, nickname, role, ibdType)))
				.andExpect(status().isOk());
		String body = mockMvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123"}
						""".formatted(username)))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return "Bearer " + JsonPath.read(body, "$.data.accessToken");
	}

	/** 환자가 실제 API로 코드를 발급받고, 보호자가 그 코드로 연결한다. 공개 범위는 전부 비공개로 시작한다 */
	private void link(String patientToken, String guardianToken) throws Exception {
		String body = perform(post("/api/my-guardian/invite-code"), patientToken)
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String code = JsonPath.read(body, "$.data.code");
		perform(post("/api/guardian/patients").contentType(MediaType.APPLICATION_JSON)
				.content("{\"code\": \"%s\"}".formatted(code)), guardianToken)
				.andExpect(status().isOk());
		// 공개 범위를 열 수 있도록 환자가 건강정보 공개에 동의한다 (G26, design.md 8장)
		perform(post("/api/my-guardian/consent").contentType(MediaType.APPLICATION_JSON)
				.content("{\"documentVersion\": \"%s\"}".formatted(GuardianShareConsent.CURRENT_DOCUMENT_VERSION)), patientToken)
				.andExpect(status().isOk());
	}

	/** 환자가 수면 공개 범위만 바꾼다. 나머지 종류는 비공개다 */
	private void setSleepAccess(String patientToken, String level) throws Exception {
		perform(put("/api/my-guardian/access").contentType(MediaType.APPLICATION_JSON).content("""
				{"meal": "PRIVATE", "bowel": "PRIVATE", "medication": "PRIVATE", "weight": "PRIVATE", "sleep": "%s"}
				""".formatted(level)), patientToken)
				.andExpect(status().isOk());
	}

	private long id(String username) {
		return userRepository.findByUsername(username).orElseThrow().getId();
	}

	/** sleepMinutes에 JSON 값을 그대로 넣는다 ("null"이면 null) */
	private static String sleepJson(String minutes) {
		return "{\"sleepMinutes\": " + minutes + "}";
	}

	private static String sleepPath(long patientId) {
		return "/api/guardian/patients/" + patientId + "/record/sleep";
	}

	private ResultActions perform(MockHttpServletRequestBuilder builder, String token) throws Exception {
		return mockMvc.perform(builder.header("Authorization", token));
	}

	private ResultActions call(Endpoint endpoint, long patientId, String token) throws Exception {
		return perform(endpoint.builder.apply(this, sleepPath(patientId)), token);
	}

	/** 보호자가 patientId의 date 수면 시간을 저장한다 */
	private ResultActions guardianSave(long patientId, LocalDate date, String minutes) throws Exception {
		return perform(put(sleepPath(patientId) + "/" + date).contentType(MediaType.APPLICATION_JSON)
				.content(sleepJson(minutes)), guardian1Token);
	}

	/** 환자가 자기 수면 API로 저장한다 */
	private ResultActions patientSave(LocalDate date, String minutes, String patientToken) throws Exception {
		return perform(put("/api/record/sleep/" + date).contentType(MediaType.APPLICATION_JSON)
				.content(sleepJson(minutes)), patientToken);
	}

	/** 환자가 자기 수면 API로 하루를 조회한다 */
	private ResultActions patientList(LocalDate date, String patientToken) throws Exception {
		return perform(get("/api/record/sleep").param("from", date.toString()).param("to", date.toString()), patientToken);
	}

	private static void expectAccessDenied(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.message").value(MSG_ACCESS_NOT_FOUND))
				.andExpect(jsonPath("$.data").value(nullValue()));
	}

	private static void expectSleepNotFound(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value(MSG_SLEEP_NOT_FOUND));
	}

	private static void expectBadRequest(ResultActions result, String message) throws Exception {
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.message").value(message));
	}

	/** sleep_record의 모든 행 */
	private List<Map<String, Object>> snapshot() {
		return jdbc.queryForList("select * from sleep_record order by id");
	}

	private int rowCount(long userId) {
		return jdbc.queryForObject("select count(*) from sleep_record where user_id = ?", Integer.class, userId);
	}

	private Long rowId(long userId, LocalDate date) {
		return jdbc.queryForObject("select id from sleep_record where user_id = ? and record_date = ?",
				Long.class, userId, date);
	}

	private Long lastWrittenBy(long userId, LocalDate date) {
		return jdbc.queryForObject("select last_written_by_id from sleep_record where user_id = ? and record_date = ?",
				Long.class, userId, date);
	}

	private Integer minutesOf(long userId, LocalDate date) {
		return jdbc.queryForObject("select sleep_minutes from sleep_record where user_id = ? and record_date = ?",
				Integer.class, userId, date);
	}

	// ===== 공개 범위별 =====

	@Nested
	@DisplayName("공개 범위별로")
	class ByAccess {

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("비공개면 3개 API 모두 404·G007이고 DB는 그대로다")
		void privateDeniesAll(Endpoint endpoint) throws Exception {
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1, guardian1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("보기만이면 조회만 200이고, 등록·수정·삭제는 404·G007이며 DB는 그대로다")
		void viewAllowsReadOnly(Endpoint endpoint) throws Exception {
			setSleepAccess(patient1Token, "VIEW");
			var before = snapshot();

			ResultActions result = call(endpoint, patient1, guardian1Token);

			if (endpoint.write) {
				expectAccessDenied(result);
			} else {
				result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
			}
			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("수정 가능이면 3개 API 모두 200이다")
		void editAllowsAll(Endpoint endpoint) throws Exception {
			setSleepAccess(patient1Token, "EDIT");

			call(endpoint, patient1, guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true));
		}

		@Test
		@DisplayName("다른 종류를 수정 가능으로 열어도 수면이 비공개면 막힌다")
		void otherKindsDoNotOpenSleep() throws Exception {
			perform(put("/api/my-guardian/access").contentType(MediaType.APPLICATION_JSON).content("""
					{"meal": "EDIT", "bowel": "EDIT", "medication": "EDIT", "weight": "EDIT", "sleep": "PRIVATE"}
					"""), patient1Token).andExpect(status().isOk());
			var before = snapshot();

			for (Endpoint endpoint : Endpoint.values()) {
				expectAccessDenied(call(endpoint, patient1, guardian1Token));
			}
			assertThat(snapshot()).isEqualTo(before);
		}
	}

	// ===== 조회 =====

	@Nested
	@DisplayName("조회 (보기만)")
	class Read {

		@BeforeEach
		void view() throws Exception {
			setSleepAccess(patient1Token, "VIEW");
		}

		@Test
		@DisplayName("기간 조회는 환자의 수면 기록만 환자 API와 같은 모양으로 준다")
		void listSameAsPatient() throws Exception {
			String guardianBody = perform(get(sleepPath(patient1)).param("from", today.toString()).param("to", today.toString()),
					guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].date").value(today.toString()))
					.andExpect(jsonPath("$.data[0].sleepMinutes").value(420))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(false))
					.andReturn().getResponse().getContentAsString();
			String patientBody = patientList(today, patient1Token)
					.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

			assertThat(guardianBody).isEqualTo(patientBody);
		}

		@Test
		@DisplayName("기간 조회는 날짜순이고 from·to 날짜를 모두 포함하며, 기간 밖의 기록은 빠진다")
		void periodBoundaries() throws Exception {
			LocalDate yesterday = today.minusDays(1);
			// 오늘 기록이 먼저 만들어졌으므로 id 순서와 날짜 순서가 다르다
			patientSave(yesterday, "390", patient1Token).andExpect(status().isOk());
			patientSave(today.minusDays(2), "360", patient1Token).andExpect(status().isOk());

			perform(get(sleepPath(patient1)).param("from", yesterday.toString()).param("to", today.toString()), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(2)))
					.andExpect(jsonPath("$.data[0].date").value(yesterday.toString()))
					.andExpect(jsonPath("$.data[0].sleepMinutes").value(390))
					.andExpect(jsonPath("$.data[1].date").value(today.toString()));
			perform(get(sleepPath(patient1)).param("from", today.minusDays(5).toString())
					.param("to", today.minusDays(3).toString()), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("from이 to보다 늦으면 기존처럼 400·날짜 범위 문구다")
		void invalidRange() throws Exception {
			expectBadRequest(perform(get(sleepPath(patient1)).param("from", today.toString())
					.param("to", today.minusDays(1).toString()), guardian1Token), MSG_INVALID_DATE_RANGE);
		}

		@Test
		@DisplayName("환자2 경로에서는 환자2의 수면 기록만 보인다")
		void eachPatientOwnPath() throws Exception {
			setSleepAccess(patient2Token, "VIEW");

			perform(get(sleepPath(patient2)).param("from", today.toString()).param("to", today.toString()), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].sleepMinutes").value(480));
		}
	}

	// ===== 등록·수정·삭제 =====

	@Nested
	@DisplayName("등록·수정·삭제 (수정 가능)")
	class Write {

		@BeforeEach
		void edit() throws Exception {
			setSleepAccess(patient1Token, "EDIT");
		}

		@Test
		@DisplayName("기록이 없던 날짜에 저장하면 환자의 기록이 생기고, 작성자는 보호자이며 writtenByGuardian이 true다")
		void createNewDate() throws Exception {
			LocalDate yesterday = today.minusDays(1);

			guardianSave(patient1, yesterday, "300")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.date").value(yesterday.toString()))
					.andExpect(jsonPath("$.data.sleepMinutes").value(300))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));

			assertThat(rowCount(patient1)).isEqualTo(2);
			assertThat(minutesOf(patient1, yesterday)).isEqualTo(300);
			assertThat(lastWrittenBy(patient1, yesterday)).isEqualTo(guardian1);
			patientList(yesterday, patient1Token)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].sleepMinutes").value(300))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("환자가 쓴 날짜에 저장하면 한 줄을 유지한 채 값이 바뀌고, 작성자가 보호자로 바뀐다 (덮어쓰기도 저장, Q13)")
		void overwritePatientRecord() throws Exception {
			Long rowId = rowId(patient1, today);
			assertThat(lastWrittenBy(patient1, today)).isEqualTo(patient1);

			guardianSave(patient1, today, "450")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.date").value(today.toString()))
					.andExpect(jsonPath("$.data.sleepMinutes").value(450))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));

			assertThat(rowCount(patient1)).isEqualTo(1);
			assertThat(rowId(patient1, today)).isEqualTo(rowId);
			assertThat(minutesOf(patient1, today)).isEqualTo(450);
			assertThat(lastWrittenBy(patient1, today)).isEqualTo(guardian1);
			patientList(today, patient1Token)
					.andExpect(jsonPath("$.data[0].sleepMinutes").value(450))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("보호자는 자기 수면 기록이 생기지 않는다")
		void noGuardianSleep() throws Exception {
			guardianSave(patient1, today.minusDays(1), "330").andExpect(status().isOk());

			assertThat(rowCount(guardian1)).isZero();
		}

		@Test
		@DisplayName("보호자가 쓴 날짜를 환자가 덮어쓰면 writtenByGuardian이 false가 된다 (Q13)")
		void patientOverwriteClearsMark() throws Exception {
			LocalDate yesterday = today.minusDays(1);
			guardianSave(patient1, yesterday, "330").andExpect(status().isOk());

			patientSave(yesterday, "510", patient1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(lastWrittenBy(patient1, yesterday)).isEqualTo(patient1);
			perform(get(sleepPath(patient1)).param("from", yesterday.toString()).param("to", yesterday.toString()), guardian1Token)
					.andExpect(jsonPath("$.data[0].sleepMinutes").value(510))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("환자가 덮어쓴 날짜를 보호자가 다시 덮어쓰면 다시 true가 된다 (Q13)")
		void guardianOverwriteAgain() throws Exception {
			guardianSave(patient1, today, "540").andExpect(status().isOk());
			patientSave(today, "570", patient1Token).andExpect(status().isOk());
			assertThat(lastWrittenBy(patient1, today)).isEqualTo(patient1);

			guardianSave(patient1, today, "600")
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));
			assertThat(lastWrittenBy(patient1, today)).isEqualTo(guardian1);
			assertThat(rowCount(patient1)).isEqualTo(1);
		}

		@Test
		@DisplayName("연결을 해제해도 보호자 작성 표시는 남는다 (4.4, Q14)")
		void markStaysAfterDisconnect() throws Exception {
			guardianSave(patient1, today, "540").andExpect(status().isOk());

			perform(delete("/api/my-guardian"), patient1Token).andExpect(status().isOk());

			assertThat(lastWrittenBy(patient1, today)).isEqualTo(guardian1);
			patientList(today, patient1Token).andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("삭제하면 그 날짜 기록이 지워지고 data는 null이며, 같은 날짜의 환자2 기록은 남는다")
		void deleteSleep() throws Exception {
			perform(delete(sleepPath(patient1) + "/" + today), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data").value(nullValue()));

			assertThat(rowCount(patient1)).isZero();
			assertThat(rowCount(patient2)).isEqualTo(1);
			patientList(today, patient1Token).andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("기록이 없는 날짜를 삭제하면 기존 수면 404이고 DB는 그대로다")
		void deleteMissingDate() throws Exception {
			var before = snapshot();

			expectSleepNotFound(perform(delete(sleepPath(patient1) + "/" + today.minusDays(1)), guardian1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("환자2에게만 기록이 있는 날짜를 환자1 경로로 삭제하면 기존 수면 404이고 환자2의 기록은 남는다")
		void deleteOnlyOtherPatientsDate() throws Exception {
			setSleepAccess(patient2Token, "EDIT");
			LocalDate yesterday = today.minusDays(1);
			patientSave(yesterday, "450", patient2Token).andExpect(status().isOk());
			var before = snapshot();

			expectSleepNotFound(perform(delete(sleepPath(patient1) + "/" + yesterday), guardian1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("환자2 경로로 저장하면 환자2의 기록만 바뀌고, 같은 날짜의 환자1 기록은 그대로다")
		void saveForOtherPatient() throws Exception {
			setSleepAccess(patient2Token, "EDIT");

			guardianSave(patient2, today, "510").andExpect(status().isOk());
			guardianSave(patient2, today.minusDays(1), "540").andExpect(status().isOk());

			assertThat(minutesOf(patient2, today)).isEqualTo(510);
			assertThat(lastWrittenBy(patient2, today)).isEqualTo(guardian1);
			assertThat(lastWrittenBy(patient2, today.minusDays(1))).isEqualTo(guardian1);
			assertThat(rowCount(patient2)).isEqualTo(2);
			assertThat(minutesOf(patient1, today)).isEqualTo(420);
			assertThat(lastWrittenBy(patient1, today)).isEqualTo(patient1);
			assertThat(rowCount(patient1)).isEqualTo(1);
		}
	}

	// ===== 기존 검증 =====

	@Nested
	@DisplayName("기존 검증이 보호자 요청에도 적용된다")
	class ExistingValidation {

		@Test
		@DisplayName("수정 가능이어도 미래 날짜는 400·미래 날짜 문구이고 DB는 그대로다")
		void futureDate() throws Exception {
			setSleepAccess(patient1Token, "EDIT");
			var before = snapshot();

			expectBadRequest(guardianSave(patient1, today.plusDays(1), "330"), MSG_FUTURE_DATE);
			expectBadRequest(guardianSave(patient1, today.plusYears(1), "330"), MSG_FUTURE_DATE);

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"PRIVATE", "VIEW"})
		@DisplayName("수정 가능이 아니면 미래 날짜도 400이 아니라 404·G007이다 (권한 검사가 먼저)")
		void futureDateWithoutEdit(String level) throws Exception {
			setSleepAccess(patient1Token, level);
			var before = snapshot();

			expectAccessDenied(guardianSave(patient1, today.plusDays(1), "330"));

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"PRIVATE", "VIEW", "EDIT"})
		@DisplayName("수면 시간 범위·30분 단위·누락은 공개 범위와 상관없이 기존 문구로 400이고 DB는 그대로다")
		void invalidMinutes(String level) throws Exception {
			setSleepAccess(patient1Token, level);
			var before = snapshot();

			expectBadRequest(guardianSave(patient1, today, "15"), "수면 시간은 30분 이상이어야 합니다.");
			expectBadRequest(guardianSave(patient1, today, "0"), "수면 시간은 30분 이상이어야 합니다.");
			expectBadRequest(guardianSave(patient1, today, "1470"), "수면 시간은 24시간 이하여야 합니다.");
			expectBadRequest(guardianSave(patient1, today, "455"), "수면 시간은 30분 단위로 입력해 주세요.");
			expectBadRequest(guardianSave(patient1, today, "null"), "수면 시간은 필수입니다.");
			expectBadRequest(perform(put(sleepPath(patient1) + "/" + today).contentType(MediaType.APPLICATION_JSON)
					.content("{}"), guardian1Token), "수면 시간은 필수입니다.");

			assertThat(snapshot()).isEqualTo(before);
		}
	}

	// ===== 거부 =====

	@Nested
	@DisplayName("연결·역할이 맞지 않으면")
	class Denied {

		@BeforeEach
		void edit() throws Exception {
			setSleepAccess(patient1Token, "EDIT");
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("연결되지 않은 보호자는 404·G007이고 DB는 그대로다")
		void notLinkedGuardian(Endpoint endpoint) throws Exception {
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1, guardian2Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("환자가 연결을 해제한 다음 요청부터 404·G007이고 DB는 그대로다")
		void afterPatientDisconnect(Endpoint endpoint) throws Exception {
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());

			perform(delete("/api/my-guardian"), patient1Token).andExpect(status().isOk());

			var before = snapshot();
			expectAccessDenied(call(endpoint, patient1, guardian1Token));
			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("보호자가 연결을 해제한 다음 요청부터 404·G007이다")
		void afterGuardianDisconnect() throws Exception {
			perform(delete("/api/guardian/patients/" + patient1), guardian1Token).andExpect(status().isOk());
			var before = snapshot();

			for (Endpoint endpoint : Endpoint.values()) {
				expectAccessDenied(call(endpoint, patient1, guardian1Token));
			}
			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("공개 범위를 수정 가능에서 보기만으로 줄이면 다음 요청부터 쓰기가 막힌다")
		void narrowedImmediately() throws Exception {
			guardianSave(patient1, today.minusDays(1), "330").andExpect(status().isOk());

			setSleepAccess(patient1Token, "VIEW");

			var before = snapshot();
			expectAccessDenied(guardianSave(patient1, today.minusDays(2), "330"));
			expectAccessDenied(call(Endpoint.SAVE, patient1, guardian1Token));
			expectAccessDenied(call(Endpoint.DELETE, patient1, guardian1Token));
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());
			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("공개 범위를 비공개로 줄이면 다음 요청부터 조회도 막힌다")
		void narrowedToPrivate() throws Exception {
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());

			setSleepAccess(patient1Token, "PRIVATE");

			expectAccessDenied(call(Endpoint.LIST, patient1, guardian1Token));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("환자가 자기 id로 이 경로를 부르면 404·G007이고 DB는 그대로다")
		void patientOwnPath(Endpoint endpoint) throws Exception {
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1, patient1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("기타 계정이 부르면 404·G007이고 DB는 그대로다")
		void otherRole(Endpoint endpoint) throws Exception {
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1, otherToken));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("없는 환자 id는 404·G007이고 DB는 그대로다")
		void missingPatient() throws Exception {
			var before = snapshot();

			for (Endpoint endpoint : Endpoint.values()) {
				expectAccessDenied(call(endpoint, Long.MAX_VALUE, guardian1Token));
			}
			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("비공개면 기록이 없는 날짜의 삭제도 수면 404 문구가 아니라 G007 문구다")
		void privateHidesMissingDate() throws Exception {
			setSleepAccess(patient1Token, "PRIVATE");

			expectAccessDenied(perform(delete(sleepPath(patient1) + "/" + today.minusDays(1)), guardian1Token));
		}

		@Test
		@DisplayName("비공개면 from이 to보다 늦어도 400이 아니라 404·G007이다 (권한 검사가 먼저)")
		void privateHidesInvalidRange() throws Exception {
			setSleepAccess(patient1Token, "PRIVATE");

			expectAccessDenied(perform(get(sleepPath(patient1)).param("from", today.toString())
					.param("to", today.minusDays(1).toString()), guardian1Token));
		}

		@Test
		@DisplayName("토큰 없이 부르면 401이고 DB는 그대로다")
		void noToken() throws Exception {
			var before = snapshot();

			mockMvc.perform(get(sleepPath(patient1)).param("from", today.toString()).param("to", today.toString()))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(put(sleepPath(patient1) + "/" + today).contentType(MediaType.APPLICATION_JSON)
							.content(sleepJson("540")))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(delete(sleepPath(patient1) + "/" + today))
					.andExpect(status().isUnauthorized());

			assertThat(snapshot()).isEqualTo(before);
		}
	}

	// ===== 요청 형식 오류 (A안: 검증이 권한 검사보다 먼저) =====

	@Nested
	@DisplayName("요청 형식이 틀리면")
	class BadRequest {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"PRIVATE", "VIEW", "EDIT"})
		@DisplayName("공개 범위와 상관없이 400이고 DB는 그대로다")
		void badRequestBeforeAccessCheck(String level) throws Exception {
			setSleepAccess(patient1Token, level);
			var before = snapshot();

			// 깨진 JSON, 숫자가 아닌 수면 시간
			expectBadRequest(perform(put(sleepPath(patient1) + "/" + today).contentType(MediaType.APPLICATION_JSON)
					.content("{\"sleepMinutes\":"), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(put(sleepPath(patient1) + "/" + today).contentType(MediaType.APPLICATION_JSON)
					.content(sleepJson("\"여덟시간\"")), guardian1Token), MSG_BAD_REQUEST);
			// 경로 날짜 형식 오류
			for (String badDate : List.of("2026-13-01", "20261001")) {
				expectBadRequest(perform(put(sleepPath(patient1) + "/" + badDate).contentType(MediaType.APPLICATION_JSON)
						.content(sleepJson("330")), guardian1Token), MSG_BAD_REQUEST);
				expectBadRequest(perform(delete(sleepPath(patient1) + "/" + badDate), guardian1Token), MSG_BAD_REQUEST);
			}
			// 파라미터 누락·형식 오류
			expectBadRequest(perform(get(sleepPath(patient1)).param("from", today.toString()), guardian1Token),
					MSG_BAD_REQUEST);
			expectBadRequest(perform(get(sleepPath(patient1)).param("from", "2026-13-01").param("to", today.toString()),
					guardian1Token), MSG_BAD_REQUEST);
			// 환자 id 형식 오류
			expectBadRequest(perform(request(HttpMethod.GET, "/api/guardian/patients/abc/record/sleep")
					.param("from", today.toString()).param("to", today.toString()), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(request(HttpMethod.PUT, "/api/guardian/patients/abc/record/sleep/" + today)
					.contentType(MediaType.APPLICATION_JSON).content(sleepJson("330")), guardian1Token), MSG_BAD_REQUEST);

			assertThat(snapshot()).isEqualTo(before);
		}
	}
}
