package com.gutlog.domain.guardian.bowel.controller;

import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;
import com.gutlog.domain.guardian.link.repository.GuardianCodeAttemptRepository;
import com.gutlog.domain.guardian.link.repository.GuardianInviteCodeRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkHistoryRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.guardian.link.repository.GuardianShareConsentRepository;
import com.gutlog.domain.record.bowel.repository.BowelRecordRepository;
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
import java.time.LocalDateTime;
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
 * 보호자의 환자 배변 기록 API 통합 테스트 (G11, design.md 3.3, 4.3, 4.4, Q9, Q13, Q14).
 *
 * - G10(GuardianMealTest)과 같은 구조다. 연결·공개 범위 변경·해제는 이미 구현된 실제 API로 한다.
 * - 환자1은 보호자1과 연결되어 있다. 보호자1은 환자2와도 연결되어 있어서(보호자당 2명),
 *   환자1의 경로에 환자2의 배변 기록 id를 넣는 경우를 확인할 수 있다. 보호자2는 아무와도 연결되지 않았다.
 * - 막혔는지는 응답(404, G007 문구, data null)과 bowel_record 스냅숏이 그대로인지로 확인한다.
 * - 요청 형식 오류는 권한 검사보다 먼저 400이 난다. (G10 결정: A안)
 * - 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 * - 배변 시각은 오늘 00:00 기준으로 둬서 테스트를 언제 돌려도 미래 시각이 되지 않게 한다. "오늘"은 서버의 Clock 기준이다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GuardianBowelTest {

	private static final String MSG_ACCESS_NOT_FOUND = "기록을 찾을 수 없습니다.";
	private static final String MSG_BOWEL_NOT_FOUND = "배변 기록을 찾을 수 없습니다.";
	private static final String MSG_BAD_REQUEST = "잘못된 요청입니다.";
	private static final String MSG_INVALID_DATE_RANGE = "날짜 범위가 올바르지 않습니다.";

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;
	@Autowired Clock clock;

	@Autowired UserRepository userRepository;
	@Autowired GuardianInviteCodeRepository inviteCodeRepository;
	@Autowired GuardianLinkRepository linkRepository;
	@Autowired GuardianLinkHistoryRepository historyRepository;
	@Autowired GuardianShareConsentRepository consentRepository;
	@Autowired GuardianCodeAttemptRepository attemptRepository;
	@Autowired BowelRecordRepository bowelRecordRepository;

	private LocalDate today;

	private String patient1Token;
	private String patient2Token;
	private String guardian1Token;
	private String guardian2Token;
	private String otherToken;

	private long patient1;
	private long patient2;
	private long guardian1;

	/** 환자1이 직접 쓴 배변 기록 (오늘 00:00, 혈변 없음, TYPE_4, 통증 2, 메모 "아침") */
	private long patient1BowelId;
	/** 환자2가 직접 쓴 배변 기록 */
	private long patient2BowelId;

	/** 보호자의 배변 API 5개. write는 EDIT가 있어야 하는 요청인지다 */
	enum Endpoint {
		LIST("기간 조회", false, (t, path) -> get(path).param("from", t.today.toString()).param("to", t.today.toString())),
		GET("단건 조회", false, (t, path) -> get(path + "/" + t.patient1BowelId)),
		CREATE("등록", true, (t, path) -> post(path).contentType(MediaType.APPLICATION_JSON)
				.content(bowelJson(t.today.atStartOfDay(), true, "TYPE_6", 7, "보호자 등록"))),
		UPDATE("수정", true, (t, path) -> put(path + "/" + t.patient1BowelId).contentType(MediaType.APPLICATION_JSON)
				.content(bowelJson(t.today.atStartOfDay(), true, "TYPE_6", 7, "보호자 수정"))),
		DELETE("삭제", true, (t, path) -> delete(path + "/" + t.patient1BowelId));

		final String label;
		final boolean write;
		final BiFunction<GuardianBowelTest, String, MockHttpServletRequestBuilder> builder;

		Endpoint(String label, boolean write, BiFunction<GuardianBowelTest, String, MockHttpServletRequestBuilder> builder) {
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

		patient1BowelId = idOf(perform(post("/api/record/bowel").contentType(MediaType.APPLICATION_JSON)
				.content(bowelJson(today.atStartOfDay(), false, "TYPE_4", 2, "아침")), patient1Token));
		patient2BowelId = idOf(perform(post("/api/record/bowel").contentType(MediaType.APPLICATION_JSON)
				.content(bowelJson(today.atStartOfDay(), false, "TYPE_3", 0, null)), patient2Token));
	}

	@AfterEach
	void cleanUp() {
		bowelRecordRepository.deleteAllInBatch();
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

	/** 환자가 배변 공개 범위만 바꾼다. 나머지 종류는 비공개다 */
	private void setBowelAccess(String patientToken, String level) throws Exception {
		perform(put("/api/my-guardian/access").contentType(MediaType.APPLICATION_JSON).content("""
				{"meal": "PRIVATE", "bowel": "%s", "medication": "PRIVATE", "weight": "PRIVATE", "sleep": "PRIVATE"}
				""".formatted(level)), patientToken)
				.andExpect(status().isOk());
	}

	private long id(String username) {
		return userRepository.findByUsername(username).orElseThrow().getId();
	}

	/** memo가 null이면 memo 필드를 빼고 보낸다 */
	private static String bowelJson(LocalDateTime bowelAt, boolean bleeding, String condition, int painLevel, String memo) {
		String memoField = memo == null ? "" : ", \"memo\": \"%s\"".formatted(memo);
		return "{\"bowelAt\": \"%s\", \"bleeding\": %s, \"bowelCondition\": \"%s\", \"painLevel\": %d%s}"
				.formatted(bowelAt, bleeding, condition, painLevel, memoField);
	}

	private String simpleBowelJson() {
		return bowelJson(today.atStartOfDay(), false, "TYPE_4", 1, null);
	}

	private static String bowelPath(long patientId) {
		return "/api/guardian/patients/" + patientId + "/record/bowel";
	}

	private ResultActions perform(MockHttpServletRequestBuilder builder, String token) throws Exception {
		return mockMvc.perform(builder.header("Authorization", token));
	}

	private ResultActions call(Endpoint endpoint, long patientId, String token) throws Exception {
		return perform(endpoint.builder.apply(this, bowelPath(patientId)), token);
	}

	private static long idOf(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	private static void expectAccessDenied(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.message").value(MSG_ACCESS_NOT_FOUND))
				.andExpect(jsonPath("$.data").value(nullValue()));
	}

	private static void expectBowelNotFound(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value(MSG_BOWEL_NOT_FOUND));
	}

	/** bowel_record의 모든 행 */
	private List<Map<String, Object>> snapshot() {
		return jdbc.queryForList("select * from bowel_record order by id");
	}

	private Long lastWrittenBy(long bowelId) {
		return jdbc.queryForObject("select last_written_by_id from bowel_record where id = ?", Long.class, bowelId);
	}

	private Long ownerOf(long bowelId) {
		return jdbc.queryForObject("select user_id from bowel_record where id = ?", Long.class, bowelId);
	}

	/** 환자 본인 API로 본 배변 기록 */
	private ResultActions patientGet(long bowelId, String patientToken) throws Exception {
		return perform(get("/api/record/bowel/" + bowelId), patientToken);
	}

	// ===== 공개 범위별 =====

	@Nested
	@DisplayName("공개 범위별로")
	class ByAccess {

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("비공개면 5개 API 모두 404·G007이고 DB는 그대로다")
		void privateDeniesAll(Endpoint endpoint) throws Exception {
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1, guardian1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("보기만이면 조회 2개만 200이고, 등록·수정·삭제는 404·G007이며 DB는 그대로다")
		void viewAllowsReadOnly(Endpoint endpoint) throws Exception {
			setBowelAccess(patient1Token, "VIEW");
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
		@DisplayName("수정 가능이면 5개 API 모두 200이다")
		void editAllowsAll(Endpoint endpoint) throws Exception {
			setBowelAccess(patient1Token, "EDIT");

			call(endpoint, patient1, guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true));
		}

		@Test
		@DisplayName("다른 종류를 수정 가능으로 열어도 배변이 비공개면 막힌다")
		void otherKindsDoNotOpenBowel() throws Exception {
			perform(put("/api/my-guardian/access").contentType(MediaType.APPLICATION_JSON).content("""
					{"meal": "EDIT", "bowel": "PRIVATE", "medication": "EDIT", "weight": "EDIT", "sleep": "EDIT"}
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
			setBowelAccess(patient1Token, "VIEW");
		}

		@Test
		@DisplayName("기간 조회는 환자의 배변 기록만 환자 API와 같은 모양으로 준다")
		void listSameAsPatient() throws Exception {
			String guardianBody = perform(get(bowelPath(patient1)).param("from", today.toString()).param("to", today.toString()),
					guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(patient1BowelId))
					.andExpect(jsonPath("$.data[0].bowelAt").value(today + "T00:00:00"))
					.andExpect(jsonPath("$.data[0].bleeding").value(false))
					.andExpect(jsonPath("$.data[0].bowelCondition").value("TYPE_4"))
					.andExpect(jsonPath("$.data[0].painLevel").value(2))
					.andExpect(jsonPath("$.data[0].memo").value("아침"))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(false))
					.andReturn().getResponse().getContentAsString();
			String patientBody = perform(get("/api/record/bowel").param("from", today.toString()).param("to", today.toString()),
					patient1Token)
					.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

			assertThat(guardianBody).isEqualTo(patientBody);
		}

		@Test
		@DisplayName("기간 조회는 시각 순이고 from·to 날짜를 모두 포함하며, 기간 밖의 기록은 빠진다")
		void periodBoundaries() throws Exception {
			LocalDate yesterday = today.minusDays(1);
			long lateYesterday = idOf(perform(post("/api/record/bowel").contentType(MediaType.APPLICATION_JSON)
					.content(bowelJson(yesterday.atTime(23, 59, 59), false, "TYPE_4", 0, null)), patient1Token));
			long earlyYesterday = idOf(perform(post("/api/record/bowel").contentType(MediaType.APPLICATION_JSON)
					.content(bowelJson(yesterday.atStartOfDay(), false, "TYPE_4", 0, null)), patient1Token));
			perform(post("/api/record/bowel").contentType(MediaType.APPLICATION_JSON)
					.content(bowelJson(today.minusDays(2).atTime(23, 59, 59), false, "TYPE_4", 0, null)), patient1Token)
					.andExpect(status().isOk());

			perform(get(bowelPath(patient1)).param("from", yesterday.toString()).param("to", today.toString()), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(3)))
					.andExpect(jsonPath("$.data[0].id").value(earlyYesterday))
					.andExpect(jsonPath("$.data[1].id").value(lateYesterday))
					.andExpect(jsonPath("$.data[2].id").value(patient1BowelId));
			perform(get(bowelPath(patient1)).param("from", today.minusDays(5).toString())
					.param("to", today.minusDays(3).toString()), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("단건 조회는 환자 API와 같은 모양으로 준다")
		void single() throws Exception {
			String guardianBody = perform(get(bowelPath(patient1) + "/" + patient1BowelId), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.id").value(patient1BowelId))
					.andExpect(jsonPath("$.data.memo").value("아침"))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false))
					.andReturn().getResponse().getContentAsString();
			String patientBody = patientGet(patient1BowelId, patient1Token)
					.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

			assertThat(guardianBody).isEqualTo(patientBody);
		}

		@Test
		@DisplayName("from이 to보다 늦으면 기존처럼 400·날짜 범위 문구다")
		void invalidRange() throws Exception {
			perform(get(bowelPath(patient1)).param("from", today.toString())
					.param("to", today.minusDays(1).toString()), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_INVALID_DATE_RANGE));
		}

		@Test
		@DisplayName("없는 배변 기록 id는 기존 배변 404 문구다")
		void missingBowel() throws Exception {
			expectBowelNotFound(perform(get(bowelPath(patient1) + "/" + Long.MAX_VALUE), guardian1Token));
		}

		@Test
		@DisplayName("환자1 경로에 환자2의 배변 기록 id를 넣으면 기존 배변 404다 (보호자가 환자2에게 수정 가능이어도)")
		void otherPatientsBowel() throws Exception {
			setBowelAccess(patient2Token, "EDIT");

			expectBowelNotFound(perform(get(bowelPath(patient1) + "/" + patient2BowelId), guardian1Token));
		}

		@Test
		@DisplayName("환자2 경로에서는 환자2의 배변 기록만 보인다")
		void eachPatientOwnPath() throws Exception {
			setBowelAccess(patient2Token, "VIEW");

			perform(get(bowelPath(patient2)).param("from", today.toString()).param("to", today.toString()), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(patient2BowelId));
		}
	}

	// ===== 등록·수정·삭제 =====

	@Nested
	@DisplayName("등록·수정·삭제 (수정 가능)")
	class Write {

		@BeforeEach
		void edit() throws Exception {
			setBowelAccess(patient1Token, "EDIT");
		}

		@Test
		@DisplayName("등록하면 환자의 배변 기록으로 저장되고, 작성자는 보호자이며 writtenByGuardian이 true다")
		void create() throws Exception {
			long bowelId = idOf(perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(bowelJson(today.atTime(9, 30), true, "TYPE_6", 7, "복통")), guardian1Token)
					.andExpect(jsonPath("$.data.bowelAt").value(today + "T09:30:00"))
					.andExpect(jsonPath("$.data.bleeding").value(true))
					.andExpect(jsonPath("$.data.bowelCondition").value("TYPE_6"))
					.andExpect(jsonPath("$.data.painLevel").value(7))
					.andExpect(jsonPath("$.data.memo").value("복통"))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true)));

			assertThat(ownerOf(bowelId)).isEqualTo(patient1);
			assertThat(lastWrittenBy(bowelId)).isEqualTo(guardian1);
			patientGet(bowelId, patient1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.memo").value("복통"))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("보호자는 자기 배변 기록이 생기지 않는다")
		void noGuardianBowel() throws Exception {
			perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token).andExpect(status().isOk());

			assertThat(jdbc.queryForObject("select count(*) from bowel_record where user_id = ?", Integer.class, guardian1))
					.isZero();
		}

		@Test
		@DisplayName("환자가 쓴 기록을 수정하면 전체 교체되고(빠진 메모는 지워진다), 작성자가 보호자로 바뀐다")
		void editPatientBowel() throws Exception {
			assertThat(lastWrittenBy(patient1BowelId)).isEqualTo(patient1);

			perform(put(bowelPath(patient1) + "/" + patient1BowelId).contentType(MediaType.APPLICATION_JSON)
					.content(bowelJson(today.minusDays(1).atTime(21, 0), true, "TYPE_7", 9, null)), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.id").value(patient1BowelId))
					.andExpect(jsonPath("$.data.bowelAt").value(today.minusDays(1) + "T21:00:00"))
					.andExpect(jsonPath("$.data.bleeding").value(true))
					.andExpect(jsonPath("$.data.bowelCondition").value("TYPE_7"))
					.andExpect(jsonPath("$.data.painLevel").value(9))
					.andExpect(jsonPath("$.data.memo").value(nullValue()))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));

			assertThat(ownerOf(patient1BowelId)).isEqualTo(patient1);
			assertThat(lastWrittenBy(patient1BowelId)).isEqualTo(guardian1);
			assertThat(jdbc.queryForObject("select memo from bowel_record where id = ?", String.class, patient1BowelId))
					.isNull();
			patientGet(patient1BowelId, patient1Token)
					.andExpect(jsonPath("$.data.bowelCondition").value("TYPE_7"))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("보호자가 쓴 기록을 환자가 고치면 writtenByGuardian이 false가 된다 (Q13)")
		void patientEditClearsMark() throws Exception {
			long bowelId = idOf(perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token));

			perform(put("/api/record/bowel/" + bowelId).contentType(MediaType.APPLICATION_JSON)
					.content(bowelJson(today.atStartOfDay(), false, "TYPE_5", 3, "환자 수정")), patient1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(lastWrittenBy(bowelId)).isEqualTo(patient1);
			perform(get(bowelPath(patient1) + "/" + bowelId), guardian1Token)
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("환자가 고친 기록을 보호자가 다시 고치면 다시 true가 된다 (Q13)")
		void guardianEditAgain() throws Exception {
			perform(put(bowelPath(patient1) + "/" + patient1BowelId).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token).andExpect(status().isOk());
			perform(put("/api/record/bowel/" + patient1BowelId).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), patient1Token).andExpect(status().isOk());
			assertThat(lastWrittenBy(patient1BowelId)).isEqualTo(patient1);

			perform(put(bowelPath(patient1) + "/" + patient1BowelId).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token)
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));
			assertThat(lastWrittenBy(patient1BowelId)).isEqualTo(guardian1);
		}

		@Test
		@DisplayName("연결을 해제해도 보호자 작성 표시는 남는다 (4.4, Q14)")
		void markStaysAfterDisconnect() throws Exception {
			long bowelId = idOf(perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token));

			perform(delete("/api/my-guardian"), patient1Token).andExpect(status().isOk());

			assertThat(lastWrittenBy(bowelId)).isEqualTo(guardian1);
			patientGet(bowelId, patient1Token).andExpect(jsonPath("$.data.writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("삭제하면 기록이 지워지고 data는 null이며, 환자 API로도 404다")
		void deleteBowel() throws Exception {
			perform(delete(bowelPath(patient1) + "/" + patient1BowelId), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data").value(nullValue()));

			assertThat(bowelRecordRepository.findById(patient1BowelId)).isEmpty();
			assertThat(bowelRecordRepository.findById(patient2BowelId)).isPresent();
			expectBowelNotFound(patientGet(patient1BowelId, patient1Token));
		}

		@Test
		@DisplayName("없는 배변 기록 id를 수정·삭제하면 기존 배변 404이고 DB는 그대로다")
		void missingBowel() throws Exception {
			var before = snapshot();

			expectBowelNotFound(perform(put(bowelPath(patient1) + "/" + Long.MAX_VALUE).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token));
			expectBowelNotFound(perform(delete(bowelPath(patient1) + "/" + Long.MAX_VALUE), guardian1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("환자1 경로로 환자2의 배변 기록을 수정·삭제하면 기존 배변 404이고 DB는 그대로다")
		void otherPatientsBowel() throws Exception {
			setBowelAccess(patient2Token, "EDIT");
			var before = snapshot();

			expectBowelNotFound(perform(put(bowelPath(patient1) + "/" + patient2BowelId).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token));
			expectBowelNotFound(perform(delete(bowelPath(patient1) + "/" + patient2BowelId), guardian1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("환자2 경로로 등록하면 환자2의 배변 기록이 된다")
		void createForOtherPatient() throws Exception {
			setBowelAccess(patient2Token, "EDIT");

			long bowelId = idOf(perform(post(bowelPath(patient2)).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token));

			assertThat(ownerOf(bowelId)).isEqualTo(patient2);
			assertThat(lastWrittenBy(bowelId)).isEqualTo(guardian1);
		}
	}

	// ===== 거부 =====

	@Nested
	@DisplayName("연결·역할이 맞지 않으면")
	class Denied {

		@BeforeEach
		void edit() throws Exception {
			setBowelAccess(patient1Token, "EDIT");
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
			perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token).andExpect(status().isOk());

			setBowelAccess(patient1Token, "VIEW");

			var before = snapshot();
			expectAccessDenied(perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token));
			expectAccessDenied(call(Endpoint.UPDATE, patient1, guardian1Token));
			expectAccessDenied(call(Endpoint.DELETE, patient1, guardian1Token));
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());
			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("공개 범위를 비공개로 줄이면 다음 요청부터 조회도 막힌다")
		void narrowedToPrivate() throws Exception {
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());

			setBowelAccess(patient1Token, "PRIVATE");

			expectAccessDenied(call(Endpoint.LIST, patient1, guardian1Token));
			expectAccessDenied(call(Endpoint.GET, patient1, guardian1Token));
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
		@DisplayName("없는 환자 id는 404·G007이다")
		void missingPatient() throws Exception {
			for (Endpoint endpoint : Endpoint.values()) {
				expectAccessDenied(call(endpoint, Long.MAX_VALUE, guardian1Token));
			}
		}

		@Test
		@DisplayName("비공개면 없는 배변 기록 id도 배변 404 문구가 아니라 G007 문구다")
		void privateHidesMissingBowel() throws Exception {
			setBowelAccess(patient1Token, "PRIVATE");

			expectAccessDenied(perform(get(bowelPath(patient1) + "/" + Long.MAX_VALUE), guardian1Token));
			expectAccessDenied(perform(put(bowelPath(patient1) + "/" + Long.MAX_VALUE).contentType(MediaType.APPLICATION_JSON)
					.content(simpleBowelJson()), guardian1Token));
			expectAccessDenied(perform(delete(bowelPath(patient1) + "/" + Long.MAX_VALUE), guardian1Token));
		}

		@Test
		@DisplayName("비공개면 from이 to보다 늦어도 400이 아니라 404·G007이다 (권한 검사가 먼저)")
		void privateHidesInvalidRange() throws Exception {
			setBowelAccess(patient1Token, "PRIVATE");

			expectAccessDenied(perform(get(bowelPath(patient1)).param("from", today.toString())
					.param("to", today.minusDays(1).toString()), guardian1Token));
		}

		@Test
		@DisplayName("토큰 없이 부르면 401이고 DB는 그대로다")
		void noToken() throws Exception {
			var before = snapshot();

			mockMvc.perform(get(bowelPath(patient1)).param("from", today.toString()).param("to", today.toString()))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON).content(simpleBowelJson()))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(delete(bowelPath(patient1) + "/" + patient1BowelId))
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
			setBowelAccess(patient1Token, level);
			var before = snapshot();
			String at = today + "T00:00:00";

			// 필수값 누락 (@Valid)
			perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content("{\"bleeding\": false, \"bowelCondition\": \"TYPE_4\", \"painLevel\": 1}"), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("배변 시간은 필수입니다."));
			perform(put(bowelPath(patient1) + "/" + patient1BowelId).contentType(MediaType.APPLICATION_JSON)
					.content("{\"bowelAt\": \"%s\", \"bowelCondition\": \"TYPE_4\", \"painLevel\": 1}".formatted(at)), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("혈변 여부는 필수입니다."));
			// 통증 범위
			perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(bowelJson(today.atStartOfDay(), false, "TYPE_4", 11, null)), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("통증은 10 이하여야 합니다."));
			perform(put(bowelPath(patient1) + "/" + patient1BowelId).contentType(MediaType.APPLICATION_JSON)
					.content(bowelJson(today.atStartOfDay(), false, "TYPE_4", -1, null)), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("통증은 0 이상이어야 합니다."));
			// 메모 길이
			perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(bowelJson(today.atStartOfDay(), false, "TYPE_4", 1, "가".repeat(501))), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("메모는 최대 500자까지 입력 가능합니다."));
			// 없는 enum 값, 깨진 JSON
			perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(bowelJson(today.atStartOfDay(), false, "TYPE_8", 1, null)), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			perform(post(bowelPath(patient1)).contentType(MediaType.APPLICATION_JSON).content("{\"bowelAt\":"),
					guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			// 파라미터 누락·형식 오류
			perform(get(bowelPath(patient1)).param("from", today.toString()), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			perform(get(bowelPath(patient1)).param("from", "2026-13-01").param("to", today.toString()), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			perform(get(bowelPath(patient1) + "/abc"), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			perform(delete(bowelPath(patient1) + "/abc"), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			perform(request(HttpMethod.GET, "/api/guardian/patients/abc/record/bowel")
					.param("from", today.toString()).param("to", today.toString()), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));

			assertThat(snapshot()).isEqualTo(before);
		}
	}
}
