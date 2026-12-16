package com.gutlog.domain.guardian.medication.controller;

import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;
import com.gutlog.domain.guardian.link.repository.GuardianCodeAttemptRepository;
import com.gutlog.domain.guardian.link.repository.GuardianInviteCodeRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkHistoryRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.guardian.link.repository.GuardianShareConsentRepository;
import com.gutlog.domain.record.medication.entity.DosageForm;
import com.gutlog.domain.record.medication.repository.MedicationLogRepository;
import com.gutlog.domain.record.medication.repository.MedicationScheduleRepository;
import com.gutlog.domain.record.medication.repository.MedicineRepository;
import com.gutlog.domain.record.medication.repository.UserMedicineRepository;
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
import static org.hamcrest.Matchers.contains;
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
 * 보호자의 환자 복약 기록 API 통합 테스트 (G13, design.md 3.3, 3.4, 4.3, 4.4, Q9, Q11, Q13, Q14).
 *
 * - G12(GuardianWeightTest)와 같은 구조다. 연결·공개 범위 변경·해제·약 등록은 이미 구현된 실제 API로 한다.
 * - 환자1은 보호자1과 연결되어 있다. 보호자1은 환자2와도 연결되어 있어서(보호자당 2명),
 *   환자1의 경로에 환자2의 약 id를 넣는 경우를 확인할 수 있다. 보호자2는 아무와도 연결되지 않았다.
 * - 환자1은 펜타사(하루 2회), 환자2는 펜타사(하루 1회)를 먹는다. 일정 시작일을 7일 전으로 당겨 지난 날짜도 체크할 수 있게 한다.
 *   오늘 1회차는 두 환자 모두 본인이 체크해 두었다.
 * - 체크와 복원은 저장이라 작성자가 바뀐다. 취소는 삭제 표시만 한다. (4.4, Q13)
 * - 막혔는지는 응답(404, G007 문구, data null)과 medication_log 스냅숏이 그대로인지로 확인한다.
 * - 요청 형식 오류는 권한 검사보다 먼저 400이 난다. (G10 결정: A안)
 *   회차·순서·미래 날짜·중단한 약·남의 약·from > to는 서비스 안의 판단이라 권한 검사가 먼저 돌아, 권한이 없으면 404·G007이다.
 * - 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 * - "오늘"은 서버의 Clock 기준이다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GuardianMedicationTest {

	private static final String MSG_ACCESS_NOT_FOUND = "기록을 찾을 수 없습니다.";
	private static final String MSG_USER_MEDICINE_NOT_FOUND = "복용 약을 찾을 수 없습니다.";
	private static final String MSG_BAD_REQUEST = "잘못된 요청입니다.";
	private static final String MSG_INVALID_DATE_RANGE = "날짜 범위가 올바르지 않습니다.";
	private static final String MSG_FUTURE_DATE = "미래 날짜에는 기록할 수 없습니다.";
	private static final String MSG_INVALID_DOSE = "복용 회차가 올바르지 않습니다.";
	private static final String MSG_DOSE_ORDER_CHECK = "이전 회차를 먼저 체크해 주세요.";
	private static final String MSG_DOSE_ORDER_UNCHECK = "다음 회차를 먼저 취소해 주세요.";
	private static final String MSG_STOPPED = "복용을 중단한 약에는 기록할 수 없습니다.";
	private static final String MSG_NOT_IN_USE = "그 날짜에는 복용 중인 약이 아닙니다.";

	/** 일정 시작일을 며칠 전으로 당기는지. 이보다 앞선 날짜는 "복용 중이 아닌 날"이다 */
	private static final int SCHEDULE_DAYS_BEFORE = 7;

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;
	@Autowired Clock clock;

	@Autowired UserRepository userRepository;
	@Autowired GuardianInviteCodeRepository inviteCodeRepository;
	@Autowired GuardianLinkRepository linkRepository;
	@Autowired GuardianLinkHistoryRepository historyRepository;
	@Autowired GuardianShareConsentRepository consentRepository;
	@Autowired GuardianCodeAttemptRepository attemptRepository;
	@Autowired MedicineRepository medicineRepository;
	@Autowired UserMedicineRepository userMedicineRepository;
	@Autowired MedicationScheduleRepository medicationScheduleRepository;
	@Autowired MedicationLogRepository medicationLogRepository;

	private LocalDate today;

	private String patient1Token;
	private String patient2Token;
	private String guardian1Token;
	private String guardian2Token;
	private String otherToken;

	private long patient1;
	private long patient2;
	private long guardian1;

	/** 환자1의 펜타사(하루 2회) */
	private long um1;
	/** 환자2의 펜타사(하루 1회) */
	private long um2;

	/** 보호자의 복약 API 3개. 토글은 환자1 약의 오늘 2회차를 체크한다. write는 EDIT가 있어야 하는 요청인지다 */
	enum Endpoint {
		DAILY("날짜별 조회", false, (t, path) -> get(path + "/daily").param("date", t.today.toString())),
		LIST("기간 조회", false, (t, path) -> get(path).param("from", t.today.toString()).param("to", t.today.toString())),
		TOGGLE("체크 토글", true, (t, path) -> post(path + "/%d/%s/%d/toggle".formatted(t.um1, t.today, 2)));

		final String label;
		final boolean write;
		final BiFunction<GuardianMedicationTest, String, MockHttpServletRequestBuilder> builder;

		Endpoint(String label, boolean write, BiFunction<GuardianMedicationTest, String, MockHttpServletRequestBuilder> builder) {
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

		long pentasa = medicineRepository.findByGenericNameAndBrandNameAndDosageForm("메살라진", "펜타사", DosageForm.TABLET)
				.orElseThrow().getId();
		um1 = registerDaily(patient1Token, pentasa, 2);
		um2 = registerDaily(patient2Token, pentasa, 1);
		jdbc.update("update medication_schedule set effective_from = ?", today.minusDays(SCHEDULE_DAYS_BEFORE));

		patientToggle(patient1Token, um1, today, 1).andExpect(jsonPath("$.data.taken").value(true));
		patientToggle(patient2Token, um2, today, 1).andExpect(jsonPath("$.data.taken").value(true));
	}

	@AfterEach
	void cleanUp() {
		medicationLogRepository.deleteAllInBatch();
		medicationScheduleRepository.deleteAllInBatch();   // 일정이 복용 약을 가리키므로 먼저 지운다
		userMedicineRepository.deleteAllInBatch();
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

	/** 환자가 자기 약 API로 하루 n회 먹는 약을 등록한다 */
	private long registerDaily(String patientToken, long medicineId, int count) throws Exception {
		String body = perform(post("/api/my-medicines").contentType(MediaType.APPLICATION_JSON).content("""
				{"medicineId": %d, "scheduleType": "DAILY", "dailyDoseCount": %d}
				""".formatted(medicineId, count)), patientToken)
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	/** 환자가 복약 공개 범위만 바꾼다. 나머지 종류는 비공개다 */
	private void setMedicationAccess(String patientToken, String level) throws Exception {
		perform(put("/api/my-guardian/access").contentType(MediaType.APPLICATION_JSON).content("""
				{"meal": "PRIVATE", "bowel": "PRIVATE", "medication": "%s", "weight": "PRIVATE", "sleep": "PRIVATE"}
				""".formatted(level)), patientToken)
				.andExpect(status().isOk());
	}

	private long id(String username) {
		return userRepository.findByUsername(username).orElseThrow().getId();
	}

	private static String medicationPath(long patientId) {
		return "/api/guardian/patients/" + patientId + "/record/medication";
	}

	private ResultActions perform(MockHttpServletRequestBuilder builder, String token) throws Exception {
		return mockMvc.perform(builder.header("Authorization", token));
	}

	private ResultActions call(Endpoint endpoint, long patientId, String token) throws Exception {
		return perform(endpoint.builder.apply(this, medicationPath(patientId)), token);
	}

	/** 보호자1이 patientId 경로로 약 한 회차를 토글한다 */
	private ResultActions guardianToggle(long patientId, long userMedicineId, LocalDate date, int dose) throws Exception {
		return perform(post(medicationPath(patientId) + "/%d/%s/%d/toggle".formatted(userMedicineId, date, dose)), guardian1Token);
	}

	private ResultActions guardianDaily(long patientId, LocalDate date) throws Exception {
		return perform(get(medicationPath(patientId) + "/daily").param("date", date.toString()), guardian1Token);
	}

	private ResultActions guardianList(long patientId, LocalDate from, LocalDate to) throws Exception {
		return perform(get(medicationPath(patientId)).param("from", from.toString()).param("to", to.toString()), guardian1Token);
	}

	/** 환자가 자기 복약 API로 토글한다 */
	private ResultActions patientToggle(String patientToken, long userMedicineId, LocalDate date, int dose) throws Exception {
		return perform(post("/api/record/medication/%d/%s/%d/toggle".formatted(userMedicineId, date, dose)), patientToken);
	}

	private ResultActions patientDaily(LocalDate date, String patientToken) throws Exception {
		return perform(get("/api/record/medication/daily").param("date", date.toString()), patientToken);
	}

	private ResultActions patientList(LocalDate from, LocalDate to, String patientToken) throws Exception {
		return perform(get("/api/record/medication").param("from", from.toString()).param("to", to.toString()), patientToken);
	}

	private static String body(ResultActions result) throws Exception {
		return result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}

	private static void expectAccessDenied(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.message").value(MSG_ACCESS_NOT_FOUND))
				.andExpect(jsonPath("$.data").value(nullValue()));
	}

	private static void expectUserMedicineNotFound(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value(MSG_USER_MEDICINE_NOT_FOUND));
	}

	private static void expectBadRequest(ResultActions result, String message) throws Exception {
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.message").value(message));
	}

	/** medication_log의 모든 행 */
	private List<Map<String, Object>> snapshot() {
		return jdbc.queryForList("select * from medication_log order by id");
	}

	/** 그 약·날짜·회차의 행 수 (삭제 표시된 행 포함) */
	private int rowCount(long userMedicineId, LocalDate date, int dose) {
		return jdbc.queryForObject("select count(*) from medication_log where user_medicine_id = ? and taken_date = ? and dose_number = ?",
				Integer.class, userMedicineId, date, dose);
	}

	private Long rowId(long userMedicineId, LocalDate date, int dose) {
		return jdbc.queryForObject("select id from medication_log where user_medicine_id = ? and taken_date = ? and dose_number = ?",
				Long.class, userMedicineId, date, dose);
	}

	private Boolean deleted(long userMedicineId, LocalDate date, int dose) {
		return jdbc.queryForObject("select deleted from medication_log where user_medicine_id = ? and taken_date = ? and dose_number = ?",
				Boolean.class, userMedicineId, date, dose);
	}

	private Long lastWrittenBy(long userMedicineId, LocalDate date, int dose) {
		return jdbc.queryForObject("select last_written_by_id from medication_log where user_medicine_id = ? and taken_date = ? and dose_number = ?",
				Long.class, userMedicineId, date, dose);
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
		@DisplayName("보기만이면 조회만 200이고, 체크 토글은 404·G007이며 DB는 그대로다")
		void viewAllowsReadOnly(Endpoint endpoint) throws Exception {
			setMedicationAccess(patient1Token, "VIEW");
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
			setMedicationAccess(patient1Token, "EDIT");

			call(endpoint, patient1, guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true));
		}

		@Test
		@DisplayName("보기만이면 환자가 체크한 회차의 취소도 404·G007이고 체크는 그대로다")
		void viewCannotUncheck() throws Exception {
			setMedicationAccess(patient1Token, "VIEW");
			var before = snapshot();

			expectAccessDenied(guardianToggle(patient1, um1, today, 1));

			assertThat(snapshot()).isEqualTo(before);
			assertThat(deleted(um1, today, 1)).isFalse();
		}

		@Test
		@DisplayName("다른 종류를 수정 가능으로 열어도 복약이 비공개면 막힌다")
		void otherKindsDoNotOpenMedication() throws Exception {
			perform(put("/api/my-guardian/access").contentType(MediaType.APPLICATION_JSON).content("""
					{"meal": "EDIT", "bowel": "EDIT", "medication": "PRIVATE", "weight": "EDIT", "sleep": "EDIT"}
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
			setMedicationAccess(patient1Token, "VIEW");
		}

		@Test
		@DisplayName("날짜별 조회는 환자의 복용 현황만 환자 API와 같은 모양으로 준다")
		void dailySameAsPatient() throws Exception {
			String guardianBody = body(guardianDaily(patient1, today)
					.andExpect(jsonPath("$.data.date").value(today.toString()))
					.andExpect(jsonPath("$.data.dailyTakenCount").value(1))
					.andExpect(jsonPath("$.data.dailyTotalCount").value(2))
					.andExpect(jsonPath("$.data.medicines", hasSize(1)))
					.andExpect(jsonPath("$.data.medicines[0].userMedicineId").value(um1))
					.andExpect(jsonPath("$.data.medicines[0].medicine.brandName").value("펜타사"))
					.andExpect(jsonPath("$.data.medicines[0].takenDoses").value(contains(1)))
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", hasSize(0))));
			String patientBody = body(patientDaily(today, patient1Token));

			assertThat(guardianBody).isEqualTo(patientBody);
		}

		@Test
		@DisplayName("기간 조회는 환자의 복용 기록만 환자 API와 같은 모양으로 준다")
		void listSameAsPatient() throws Exception {
			String guardianBody = body(guardianList(patient1, today, today)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].userMedicineId").value(um1))
					.andExpect(jsonPath("$.data[0].takenDate").value(today.toString()))
					.andExpect(jsonPath("$.data[0].doseNumber").value(1))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(false)));
			String patientBody = body(patientList(today, today, patient1Token));

			assertThat(guardianBody).isEqualTo(patientBody);
		}

		@Test
		@DisplayName("기간 조회는 날짜순이고 from·to 날짜를 모두 포함하며, 기간 밖과 취소한 기록은 빠진다")
		void periodBoundaries() throws Exception {
			LocalDate yesterday = today.minusDays(1);
			// 오늘 기록이 먼저 만들어졌으므로 id 순서와 날짜 순서가 다르다
			patientToggle(patient1Token, um1, yesterday, 1).andExpect(status().isOk());
			patientToggle(patient1Token, um1, today.minusDays(3), 1).andExpect(status().isOk());
			patientToggle(patient1Token, um1, today.minusDays(2), 1).andExpect(status().isOk());
			patientToggle(patient1Token, um1, today.minusDays(2), 1).andExpect(jsonPath("$.data.taken").value(false));

			guardianList(patient1, yesterday, today)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(2)))
					.andExpect(jsonPath("$.data[0].takenDate").value(yesterday.toString()))
					.andExpect(jsonPath("$.data[1].takenDate").value(today.toString()));
			guardianList(patient1, today.minusDays(3), today.minusDays(2))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].takenDate").value(today.minusDays(3).toString()));
			guardianList(patient1, today.minusDays(6), today.minusDays(4))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("지난 날짜의 날짜별 조회도 그날 체크한 회차를 준다")
		void dailyPastDate() throws Exception {
			LocalDate yesterday = today.minusDays(1);
			patientToggle(patient1Token, um1, yesterday, 1).andExpect(status().isOk());
			patientToggle(patient1Token, um1, yesterday, 2).andExpect(status().isOk());

			guardianDaily(patient1, yesterday)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.dailyTakenCount").value(2))
					.andExpect(jsonPath("$.data.medicines[0].takenDoses").value(contains(1, 2)));
		}

		@Test
		@DisplayName("from이 to보다 늦으면 기존처럼 400·날짜 범위 문구다")
		void invalidRange() throws Exception {
			expectBadRequest(guardianList(patient1, today, today.minusDays(1)), MSG_INVALID_DATE_RANGE);
		}

		@Test
		@DisplayName("환자2 경로에서는 환자2의 약과 기록만 보인다")
		void eachPatientOwnPath() throws Exception {
			setMedicationAccess(patient2Token, "VIEW");

			guardianDaily(patient2, today)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.medicines", hasSize(1)))
					.andExpect(jsonPath("$.data.medicines[0].userMedicineId").value(um2))
					.andExpect(jsonPath("$.data.dailyTotalCount").value(1));
			guardianList(patient2, today, today)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].userMedicineId").value(um2));
		}
	}

	// ===== 체크·취소 =====

	@Nested
	@DisplayName("체크·취소 (수정 가능)")
	class Write {

		@BeforeEach
		void edit() throws Exception {
			setMedicationAccess(patient1Token, "EDIT");
		}

		@Test
		@DisplayName("보호자가 체크하면 환자의 기록이 생기고, 작성자는 보호자이며 보호자 작성 표시가 나온다")
		void guardianCheck() throws Exception {
			guardianToggle(patient1, um1, today, 2)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.userMedicineId").value(um1))
					.andExpect(jsonPath("$.data.takenDate").value(today.toString()))
					.andExpect(jsonPath("$.data.doseNumber").value(2))
					.andExpect(jsonPath("$.data.taken").value(true));

			assertThat(rowCount(um1, today, 2)).isEqualTo(1);
			assertThat(deleted(um1, today, 2)).isFalse();
			assertThat(lastWrittenBy(um1, today, 2)).isEqualTo(guardian1);
			assertThat(lastWrittenBy(um1, today, 1)).isEqualTo(patient1);
			patientDaily(today, patient1Token)
					.andExpect(jsonPath("$.data.dailyTakenCount").value(2))
					.andExpect(jsonPath("$.data.medicines[0].takenDoses").value(contains(1, 2)))
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses").value(contains(2)));
			patientList(today, today, patient1Token)
					.andExpect(jsonPath("$.data", hasSize(2)))
					.andExpect(jsonPath("$.data[0].doseNumber").value(1))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(false))
					.andExpect(jsonPath("$.data[1].doseNumber").value(2))
					.andExpect(jsonPath("$.data[1].writtenByGuardian").value(true));
			guardianDaily(patient1, today)
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses").value(contains(2)));
		}

		@Test
		@DisplayName("지난 날짜도 체크할 수 있다")
		void guardianCheckPastDate() throws Exception {
			LocalDate past = today.minusDays(SCHEDULE_DAYS_BEFORE);

			guardianToggle(patient1, um1, past, 1)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.taken").value(true));

			assertThat(lastWrittenBy(um1, past, 1)).isEqualTo(guardian1);
		}

		@Test
		@DisplayName("보호자는 자기 복용 약·기록이 생기지 않는다")
		void noGuardianMedication() throws Exception {
			guardianToggle(patient1, um1, today, 2).andExpect(status().isOk());

			assertThat(jdbc.queryForObject("select count(*) from user_medicine where user_id = ?", Integer.class, guardian1))
					.isZero();
			assertThat(jdbc.queryForObject("""
					select count(*) from medication_log l join user_medicine um on l.user_medicine_id = um.id
					where um.user_id <> ?""", Integer.class, patient1).intValue())
					.isEqualTo(1);  // 환자2가 setUp에서 체크한 1건뿐
		}

		@Test
		@DisplayName("환자가 체크한 회차를 보호자가 취소하면 삭제 표시가 되고 조회에서 빠진다")
		void guardianUncheck() throws Exception {
			guardianToggle(patient1, um1, today, 1)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.doseNumber").value(1))
					.andExpect(jsonPath("$.data.taken").value(false));

			assertThat(rowCount(um1, today, 1)).isEqualTo(1);
			assertThat(deleted(um1, today, 1)).isTrue();
			patientDaily(today, patient1Token)
					.andExpect(jsonPath("$.data.dailyTakenCount").value(0))
					.andExpect(jsonPath("$.data.medicines[0].takenDoses", hasSize(0)));
			patientList(today, today, patient1Token).andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("환자가 취소했던 회차를 보호자가 다시 체크하면 같은 행이 되살아나고 작성자가 보호자로 바뀐다 (4.4)")
		void guardianRestore() throws Exception {
			Long rowId = rowId(um1, today, 1);
			patientToggle(patient1Token, um1, today, 1).andExpect(jsonPath("$.data.taken").value(false));

			guardianToggle(patient1, um1, today, 1)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.taken").value(true));

			assertThat(rowCount(um1, today, 1)).isEqualTo(1);
			assertThat(rowId(um1, today, 1)).isEqualTo(rowId);
			assertThat(deleted(um1, today, 1)).isFalse();
			assertThat(lastWrittenBy(um1, today, 1)).isEqualTo(guardian1);
			patientDaily(today, patient1Token)
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses").value(contains(1)));
		}

		@Test
		@DisplayName("보호자가 체크한 회차를 환자가 취소했다 다시 체크하면 보호자 작성 표시가 사라진다 (Q13)")
		void patientRecheckClearsMark() throws Exception {
			guardianToggle(patient1, um1, today, 2).andExpect(status().isOk());

			patientToggle(patient1Token, um1, today, 2).andExpect(jsonPath("$.data.taken").value(false));
			patientToggle(patient1Token, um1, today, 2).andExpect(jsonPath("$.data.taken").value(true));

			assertThat(lastWrittenBy(um1, today, 2)).isEqualTo(patient1);
			guardianDaily(patient1, today)
					.andExpect(jsonPath("$.data.medicines[0].takenDoses").value(contains(1, 2)))
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", hasSize(0)));
			guardianList(patient1, today, today)
					.andExpect(jsonPath("$.data[1].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("환자가 다시 체크한 회차를 보호자가 취소했다 다시 체크하면 다시 보호자 작성이 된다 (Q13)")
		void guardianRecheckAgain() throws Exception {
			guardianToggle(patient1, um1, today, 2).andExpect(status().isOk());
			patientToggle(patient1Token, um1, today, 2).andExpect(jsonPath("$.data.taken").value(false));
			patientToggle(patient1Token, um1, today, 2).andExpect(jsonPath("$.data.taken").value(true));
			assertThat(lastWrittenBy(um1, today, 2)).isEqualTo(patient1);

			guardianToggle(patient1, um1, today, 2).andExpect(jsonPath("$.data.taken").value(false));
			guardianToggle(patient1, um1, today, 2).andExpect(jsonPath("$.data.taken").value(true));

			assertThat(lastWrittenBy(um1, today, 2)).isEqualTo(guardian1);
			assertThat(rowCount(um1, today, 2)).isEqualTo(1);
			patientList(today, today, patient1Token)
					.andExpect(jsonPath("$.data[1].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("연결을 해제해도 보호자 작성 표시는 남는다 (4.4, Q14)")
		void markStaysAfterDisconnect() throws Exception {
			guardianToggle(patient1, um1, today, 2).andExpect(status().isOk());

			perform(delete("/api/my-guardian"), patient1Token).andExpect(status().isOk());

			assertThat(lastWrittenBy(um1, today, 2)).isEqualTo(guardian1);
			patientDaily(today, patient1Token)
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses").value(contains(2)));
			patientList(today, today, patient1Token)
					.andExpect(jsonPath("$.data[1].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("환자2 경로로 체크하면 환자2의 기록만 생기고 환자1의 기록은 그대로다")
		void checkForOtherPatient() throws Exception {
			setMedicationAccess(patient2Token, "EDIT");
			LocalDate yesterday = today.minusDays(1);
			List<Map<String, Object>> patient1Logs = jdbc.queryForList(
					"select * from medication_log where user_medicine_id = ? order by id", um1);

			guardianToggle(patient2, um2, yesterday, 1)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.taken").value(true));

			assertThat(lastWrittenBy(um2, yesterday, 1)).isEqualTo(guardian1);
			assertThat(jdbc.queryForList("select * from medication_log where user_medicine_id = ? order by id", um1))
					.isEqualTo(patient1Logs);
		}
	}

	// ===== 기존 검증 =====

	@Nested
	@DisplayName("기존 검증이 보호자 요청에도 적용된다 (수정 가능)")
	class ExistingValidation {

		@BeforeEach
		void edit() throws Exception {
			setMedicationAccess(patient1Token, "EDIT");
		}

		@Test
		@DisplayName("이전 회차가 체크되지 않았으면 체크할 수 없다 (400·회차 순서 문구, DB 그대로)")
		void doseOrderCheck() throws Exception {
			var before = snapshot();

			expectBadRequest(guardianToggle(patient1, um1, today.minusDays(1), 2), MSG_DOSE_ORDER_CHECK);

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("다음 회차가 체크되어 있으면 취소할 수 없다 (400·회차 순서 문구, DB 그대로)")
		void doseOrderUncheck() throws Exception {
			patientToggle(patient1Token, um1, today, 2).andExpect(jsonPath("$.data.taken").value(true));
			var before = snapshot();

			expectBadRequest(guardianToggle(patient1, um1, today, 1), MSG_DOSE_ORDER_UNCHECK);

			assertThat(snapshot()).isEqualTo(before);
			assertThat(deleted(um1, today, 1)).isFalse();
		}

		@Test
		@DisplayName("회차가 0이거나 하루 복용 횟수보다 크면 400·회차 문구이고 DB는 그대로다")
		void invalidDoseNumber() throws Exception {
			var before = snapshot();

			expectBadRequest(guardianToggle(patient1, um1, today, 0), MSG_INVALID_DOSE);
			expectBadRequest(guardianToggle(patient1, um1, today, -1), MSG_INVALID_DOSE);
			guardianToggle(patient1, um1, today, 2).andExpect(status().isOk());
			before = snapshot();
			expectBadRequest(guardianToggle(patient1, um1, today, 3), MSG_INVALID_DOSE);

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("미래 날짜는 400·미래 날짜 문구이고 DB는 그대로다")
		void futureDate() throws Exception {
			var before = snapshot();

			expectBadRequest(guardianToggle(patient1, um1, today.plusDays(1), 1), MSG_FUTURE_DATE);
			expectBadRequest(guardianToggle(patient1, um1, today.plusYears(1), 1), MSG_FUTURE_DATE);

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("복용 일정이 시작되기 전 날짜는 400·복용 중 아님 문구이고 DB는 그대로다")
		void beforeSchedule() throws Exception {
			var before = snapshot();

			expectBadRequest(guardianToggle(patient1, um1, today.minusDays(SCHEDULE_DAYS_BEFORE + 1), 1), MSG_NOT_IN_USE);

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("중단한 약은 체크도 취소도 400·중단 문구이고 DB는 그대로다")
		void stoppedMedicine() throws Exception {
			perform(delete("/api/my-medicines/" + um1), patient1Token).andExpect(status().isOk());
			var before = snapshot();

			expectBadRequest(guardianToggle(patient1, um1, today, 2), MSG_STOPPED);
			expectBadRequest(guardianToggle(patient1, um1, today, 1), MSG_STOPPED);

			assertThat(snapshot()).isEqualTo(before);
			assertThat(deleted(um1, today, 1)).isFalse();
		}

		@Test
		@DisplayName("중단한 약의 기록은 날짜별·기간 조회에 그대로 나온다")
		void stoppedMedicineStillShown() throws Exception {
			perform(delete("/api/my-medicines/" + um1), patient1Token).andExpect(status().isOk());

			guardianDaily(patient1, today)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.medicines", hasSize(1)))
					.andExpect(jsonPath("$.data.medicines[0].stopped").value(true))
					.andExpect(jsonPath("$.data.medicines[0].takenDoses").value(contains(1)));
			guardianList(patient1, today, today)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)));
		}

		@Test
		@DisplayName("환자1 경로에 환자2의 약 id를 넣으면 기존 복용 약 404이고 환자2의 기록은 그대로다")
		void otherPatientsMedicine() throws Exception {
			setMedicationAccess(patient2Token, "EDIT");
			var before = snapshot();

			expectUserMedicineNotFound(guardianToggle(patient1, um2, today, 1));       // 환자2가 체크한 회차의 취소
			expectUserMedicineNotFound(guardianToggle(patient1, um2, today.minusDays(1), 1));

			assertThat(snapshot()).isEqualTo(before);
			assertThat(deleted(um2, today, 1)).isFalse();
		}

		@Test
		@DisplayName("없는 약 id는 기존 복용 약 404이고 DB는 그대로다")
		void missingMedicine() throws Exception {
			var before = snapshot();

			expectUserMedicineNotFound(guardianToggle(patient1, Long.MAX_VALUE, today, 1));

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"PRIVATE", "VIEW"})
		@DisplayName("수정 가능이 아니면 회차·순서·날짜·남의 약 오류도 400이 아니라 404·G007이다 (권한 검사가 먼저)")
		void validationHiddenWithoutEdit(String level) throws Exception {
			setMedicationAccess(patient1Token, level);
			setMedicationAccess(patient2Token, "EDIT");
			var before = snapshot();

			expectAccessDenied(guardianToggle(patient1, um1, today.minusDays(1), 2));                     // 회차 순서
			expectAccessDenied(guardianToggle(patient1, um1, today, 0));                                  // 회차 범위
			expectAccessDenied(guardianToggle(patient1, um1, today.plusDays(1), 1));                      // 미래 날짜
			expectAccessDenied(guardianToggle(patient1, um1, today.minusDays(SCHEDULE_DAYS_BEFORE + 1), 1)); // 일정 전
			expectAccessDenied(guardianToggle(patient1, um2, today, 1));                                  // 남의 약
			expectAccessDenied(guardianToggle(patient1, Long.MAX_VALUE, today, 1));                       // 없는 약

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("수정 가능이 아니면 중단한 약의 체크도 404·G007이다")
		void stoppedHiddenWithoutEdit() throws Exception {
			perform(delete("/api/my-medicines/" + um1), patient1Token).andExpect(status().isOk());
			setMedicationAccess(patient1Token, "VIEW");

			expectAccessDenied(guardianToggle(patient1, um1, today, 2));
		}
	}

	// ===== 거부 =====

	@Nested
	@DisplayName("연결·역할이 맞지 않으면")
	class Denied {

		@BeforeEach
		void edit() throws Exception {
			setMedicationAccess(patient1Token, "EDIT");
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
			call(Endpoint.DAILY, patient1, guardian1Token).andExpect(status().isOk());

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
		@DisplayName("공개 범위를 수정 가능에서 보기만으로 줄이면 다음 요청부터 체크·취소가 막힌다")
		void narrowedImmediately() throws Exception {
			guardianToggle(patient1, um1, today.minusDays(1), 1).andExpect(status().isOk());

			setMedicationAccess(patient1Token, "VIEW");

			var before = snapshot();
			expectAccessDenied(guardianToggle(patient1, um1, today.minusDays(1), 2));
			expectAccessDenied(guardianToggle(patient1, um1, today.minusDays(1), 1));
			expectAccessDenied(call(Endpoint.TOGGLE, patient1, guardian1Token));
			call(Endpoint.DAILY, patient1, guardian1Token).andExpect(status().isOk());
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());
			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("공개 범위를 비공개로 줄이면 다음 요청부터 조회도 막힌다")
		void narrowedToPrivate() throws Exception {
			call(Endpoint.DAILY, patient1, guardian1Token).andExpect(status().isOk());

			setMedicationAccess(patient1Token, "PRIVATE");

			expectAccessDenied(call(Endpoint.DAILY, patient1, guardian1Token));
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
		@DisplayName("비공개면 from이 to보다 늦어도 400이 아니라 404·G007이다 (권한 검사가 먼저)")
		void privateHidesInvalidRange() throws Exception {
			setMedicationAccess(patient1Token, "PRIVATE");

			expectAccessDenied(guardianList(patient1, today, today.minusDays(1)));
		}

		@Test
		@DisplayName("토큰 없이 부르면 401이고 DB는 그대로다")
		void noToken() throws Exception {
			var before = snapshot();

			mockMvc.perform(get(medicationPath(patient1) + "/daily").param("date", today.toString()))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(get(medicationPath(patient1)).param("from", today.toString()).param("to", today.toString()))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(post(medicationPath(patient1) + "/%d/%s/%d/toggle".formatted(um1, today, 2)))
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
			setMedicationAccess(patient1Token, level);
			var before = snapshot();
			String path = medicationPath(patient1);

			// 날짜별 조회: date 누락·형식 오류
			expectBadRequest(perform(get(path + "/daily"), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(get(path + "/daily").param("date", "2026-13-01"), guardian1Token), MSG_BAD_REQUEST);
			// 기간 조회: to 누락, from 형식 오류
			expectBadRequest(perform(get(path).param("from", today.toString()), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(get(path).param("from", "2026-13-01").param("to", today.toString()), guardian1Token),
					MSG_BAD_REQUEST);
			// 토글: 경로의 날짜·회차·약 id 형식 오류
			for (String badDate : List.of("2026-13-01", "20261001")) {
				expectBadRequest(perform(post(path + "/%d/%s/1/toggle".formatted(um1, badDate)), guardian1Token), MSG_BAD_REQUEST);
			}
			expectBadRequest(perform(post(path + "/%d/%s/abc/toggle".formatted(um1, today)), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(post(path + "/abc/%s/1/toggle".formatted(today)), guardian1Token), MSG_BAD_REQUEST);
			// 환자 id 형식 오류
			expectBadRequest(perform(request(HttpMethod.GET, "/api/guardian/patients/abc/record/medication/daily")
					.param("date", today.toString()), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(request(HttpMethod.GET, "/api/guardian/patients/abc/record/medication")
					.param("from", today.toString()).param("to", today.toString()), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(request(HttpMethod.POST,
					"/api/guardian/patients/abc/record/medication/%d/%s/2/toggle".formatted(um1, today)), guardian1Token),
					MSG_BAD_REQUEST);

			assertThat(snapshot()).isEqualTo(before);
		}
	}
}
