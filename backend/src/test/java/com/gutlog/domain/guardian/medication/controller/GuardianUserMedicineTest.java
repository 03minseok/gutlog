package com.gutlog.domain.guardian.medication.controller;

import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;
import com.gutlog.domain.guardian.link.repository.GuardianCodeAttemptRepository;
import com.gutlog.domain.guardian.link.repository.GuardianInviteCodeRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkHistoryRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.guardian.link.repository.GuardianShareConsentRepository;
import com.gutlog.domain.record.medication.entity.DosageForm;
import com.gutlog.domain.record.medication.entity.Medicine;
import com.gutlog.domain.record.medication.entity.MedicineCategory;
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
import org.junit.jupiter.api.RepeatedTest;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
 * 보호자의 환자 복용 약 관리 API 통합 테스트 (G14, design.md 3.3, 3.4, 4.3, 4.4, 5.4, Q9, Q11, Q13, Q14, C3, C6).
 *
 * - G13(GuardianMedicationTest)과 같은 구조다. 연결·공개 범위 변경·해제·환자의 약 등록은 이미 구현된 실제 API로 한다.
 * - 공개 범위는 복약(medication)을 따른다. 목록은 VIEW, 등록·수정·중단은 EDIT가 있어야 한다.
 * - 환자1은 보호자1과 연결되어 있다. 보호자1은 환자2와도 연결되어 있어서(보호자당 2명),
 *   환자1의 경로에 환자2의 약 id를 넣는 경우를 확인할 수 있다. 보호자2는 아무와도 연결되지 않았다.
 * - 환자1은 펜타사(하루 2회), 환자2는 펜타사(하루 1회)를 먹는다. 일정 시작일을 7일 전으로 당겨 두어,
 *   수정하면 기존 일정을 닫고 오늘부터 새 일정을 만드는 경로를 탄다. (오늘 시작한 일정이면 덮어쓴다)
 * - 작성자 규칙: 등록·수정으로 저장한 일정은 저장한 사람이 작성자다(4.4, Q13).
 *   닫히기만 하는 일정(지난날 시작한 일정을 수정할 때의 이전 일정, 중단할 때의 현재 일정)은 작성자를 바꾸지 않는다. (G14 결정)
 * - 막혔는지는 응답(404, G007 문구, data null)과 user_medicine·medication_schedule 스냅숏이 그대로인지로 확인한다.
 * - 요청 형식 오류(@Valid 포함)는 권한 검사보다 먼저 400이 난다. (G10 결정: A안)
 *   중복 약·비활성 약·복용량·남의 약·끊은 약은 서비스 안의 판단이라 권한 검사가 먼저 돌아, 권한이 없으면 404·G007이다.
 * - 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 * - "오늘"은 서버의 Clock 기준이다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GuardianUserMedicineTest {

	private static final String MSG_ACCESS_NOT_FOUND = "기록을 찾을 수 없습니다.";
	private static final String MSG_USER_MEDICINE_NOT_FOUND = "복용 약을 찾을 수 없습니다.";
	private static final String MSG_MEDICINE_NOT_FOUND = "약을 찾을 수 없습니다.";
	private static final String MSG_DUPLICATE = "이미 복용 중인 약입니다.";
	private static final String MSG_INVALID_DOSE_AMOUNT = "복용량이 올바르지 않습니다.";
	private static final String MSG_BAD_REQUEST = "잘못된 요청입니다.";

	/** 일정 시작일을 며칠 전으로 당기는지 */
	private static final int SCHEDULE_DAYS_BEFORE = 7;

	/** 수정 요청: 하루 3회 */
	private static final String DAILY_3 = """
			{"scheduleType": "DAILY", "dailyDoseCount": 3, "doseAmount": 1.5, "doseMemo": "식후"}
			""";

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

	private long pentasaId;
	private long humiraId;
	private long imuranId;
	/** 테스트에서 만든 비활성 약. 끝나면 지운다 */
	private Long inactiveMedicineId;

	/** 환자1의 펜타사(하루 2회) */
	private long um1;
	/** 환자2의 펜타사(하루 1회) */
	private long um2;

	/** 보호자의 내 약 API 4개. 등록은 휴미라, 수정·중단은 환자1의 펜타사다. write는 EDIT가 있어야 하는 요청인지다 */
	enum Endpoint {
		LIST("목록", false, (t, path) -> get(path)),
		CREATE("등록", true, (t, path) -> post(path).contentType(MediaType.APPLICATION_JSON).content(t.humiraBody())),
		EDIT("수정", true, (t, path) -> put(path + "/" + t.um1).contentType(MediaType.APPLICATION_JSON).content(DAILY_3)),
		DELETE("중단", true, (t, path) -> delete(path + "/" + t.um1));

		final String label;
		final boolean write;
		final BiFunction<GuardianUserMedicineTest, String, MockHttpServletRequestBuilder> builder;

		Endpoint(String label, boolean write, BiFunction<GuardianUserMedicineTest, String, MockHttpServletRequestBuilder> builder) {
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

		pentasaId = medicineId("메살라진", "펜타사", DosageForm.TABLET);
		humiraId = medicineId("아달리무맙", "휴미라", DosageForm.SC_INJECTION);
		imuranId = medicineId("아자티오프린", "이뮤란", DosageForm.TABLET);

		um1 = registerDaily(patient1Token, pentasaId, 2);
		um2 = registerDaily(patient2Token, pentasaId, 1);
		jdbc.update("update medication_schedule set effective_from = ?", today.minusDays(SCHEDULE_DAYS_BEFORE));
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
		if (inactiveMedicineId != null) {
			medicineRepository.deleteById(inactiveMedicineId);
		}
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

	private long medicineId(String genericName, String brandName, DosageForm form) {
		return medicineRepository.findByGenericNameAndBrandNameAndDosageForm(genericName, brandName, form).orElseThrow().getId();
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

	/** 비활성 약을 하나 만든다. 등록할 수 없는 약이다 */
	private long inactiveMedicine() {
		Medicine medicine = Medicine.create("테스트성분", "비활성약", DosageForm.TABLET, MedicineCategory.AMINOSALICYLATE);
		medicine.deactivate();
		inactiveMedicineId = medicineRepository.save(medicine).getId();
		return inactiveMedicineId;
	}

	private String humiraBody() {
		return medicineBody(humiraId);
	}

	/** 등록 요청: 2주 간격 주사 */
	private static String medicineBody(long medicineId) {
		return """
				{"medicineId": %d, "scheduleType": "INTERVAL", "intervalDays": 14, "doseMemo": "저녁"}
				""".formatted(medicineId);
	}

	private long id(String username) {
		return userRepository.findByUsername(username).orElseThrow().getId();
	}

	private static String medicinesPath(long patientId) {
		return "/api/guardian/patients/" + patientId + "/medicines";
	}

	private ResultActions perform(MockHttpServletRequestBuilder builder, String token) throws Exception {
		return mockMvc.perform(builder.header("Authorization", token));
	}

	private ResultActions call(Endpoint endpoint, long patientId, String token) throws Exception {
		return perform(endpoint.builder.apply(this, medicinesPath(patientId)), token);
	}

	private ResultActions guardianList(long patientId) throws Exception {
		return perform(get(medicinesPath(patientId)), guardian1Token);
	}

	private ResultActions guardianCreate(long patientId, String json) throws Exception {
		return perform(post(medicinesPath(patientId)).contentType(MediaType.APPLICATION_JSON).content(json), guardian1Token);
	}

	private ResultActions guardianEdit(long patientId, long userMedicineId, String json) throws Exception {
		return perform(put(medicinesPath(patientId) + "/" + userMedicineId).contentType(MediaType.APPLICATION_JSON).content(json),
				guardian1Token);
	}

	private ResultActions guardianStop(long patientId, long userMedicineId) throws Exception {
		return perform(delete(medicinesPath(patientId) + "/" + userMedicineId), guardian1Token);
	}

	/** 환자가 자기 내 약 API를 부른다 */
	private ResultActions patientList(String patientToken) throws Exception {
		return perform(get("/api/my-medicines"), patientToken);
	}

	private ResultActions patientCreate(String patientToken, String json) throws Exception {
		return perform(post("/api/my-medicines").contentType(MediaType.APPLICATION_JSON).content(json), patientToken);
	}

	private ResultActions patientEdit(String patientToken, long userMedicineId, String json) throws Exception {
		return perform(put("/api/my-medicines/" + userMedicineId).contentType(MediaType.APPLICATION_JSON).content(json), patientToken);
	}

	private ResultActions patientStop(String patientToken, long userMedicineId) throws Exception {
		return perform(delete("/api/my-medicines/" + userMedicineId), patientToken);
	}

	private ResultActions patientDaily(LocalDate date, String patientToken) throws Exception {
		return perform(get("/api/record/medication/daily").param("date", date.toString()), patientToken);
	}

	private static String body(ResultActions result) throws Exception {
		return result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}

	private static long responseId(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(body(result), "$.data.id")).longValue();
	}

	private static void expectAccessDenied(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.message").value(MSG_ACCESS_NOT_FOUND))
				.andExpect(jsonPath("$.data").value(nullValue()));
	}

	private static void expectNotFound(ResultActions result, String message) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.message").value(message));
	}

	private static void expectBadRequest(ResultActions result, String message) throws Exception {
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.message").value(message));
	}

	/** user_medicine과 medication_schedule의 모든 행 */
	private List<Map<String, Object>> snapshot() {
		List<Map<String, Object>> rows = new ArrayList<>(jdbc.queryForList("select * from user_medicine order by id"));
		rows.addAll(jdbc.queryForList("select * from medication_schedule order by id"));
		return rows;
	}

	/** 그 약의 일정 행 (시작일·id 순) */
	private List<Map<String, Object>> schedules(long userMedicineId) {
		return jdbc.queryForList("""
				select id, daily_dose_count, interval_days, effective_from, effective_to, last_written_by_id
				from medication_schedule where user_medicine_id = ? order by effective_from, id""", userMedicineId);
	}

	/** 그 약의 현재 일정(effective_to가 null) 수 */
	private int currentScheduleCount(long userMedicineId) {
		return jdbc.queryForObject("select count(*) from medication_schedule where user_medicine_id = ? and effective_to is null",
				Integer.class, userMedicineId);
	}

	/** 그 사용자의 그 약 중 끊지 않은 것의 수 */
	private int activeCount(long userId, long medicineId) {
		return jdbc.queryForObject("select count(*) from user_medicine where user_id = ? and medicine_id = ? and deleted = false",
				Integer.class, userId, medicineId);
	}

	private Map<String, Object> userMedicineRow(long userMedicineId) {
		return jdbc.queryForMap("select * from user_medicine where id = ?", userMedicineId);
	}

	private static LocalDate date(Object value) {
		if (value == null || value instanceof LocalDate) {
			return (LocalDate) value;
		}
		return ((java.sql.Date) value).toLocalDate();
	}

	private static Long longValue(Object value) {
		return value == null ? null : ((Number) value).longValue();
	}

	// ===== 공개 범위별 =====

	@Nested
	@DisplayName("공개 범위별로")
	class ByAccess {

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("비공개면 4개 API 모두 404·G007이고 DB는 그대로다")
		void privateDeniesAll(Endpoint endpoint) throws Exception {
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1, guardian1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("보기만이면 목록만 200이고, 등록·수정·중단은 404·G007이며 DB는 그대로다")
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
		@DisplayName("수정 가능이면 4개 API 모두 200이다")
		void editAllowsAll(Endpoint endpoint) throws Exception {
			setMedicationAccess(patient1Token, "EDIT");

			call(endpoint, patient1, guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true));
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

	// ===== 목록 =====

	@Nested
	@DisplayName("목록 (보기만)")
	class Read {

		@BeforeEach
		void view() throws Exception {
			setMedicationAccess(patient1Token, "VIEW");
		}

		@Test
		@DisplayName("환자의 복용 약만 환자 API와 같은 모양으로 준다")
		void listSameAsPatient() throws Exception {
			String guardianBody = body(guardianList(patient1)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(um1))
					.andExpect(jsonPath("$.data[0].medicine.brandName").value("펜타사"))
					.andExpect(jsonPath("$.data[0].scheduleType").value("DAILY"))
					.andExpect(jsonPath("$.data[0].dailyDoseCount").value(2))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(false)));
			String patientBody = body(patientList(patient1Token));

			assertThat(guardianBody).isEqualTo(patientBody);
		}

		@Test
		@DisplayName("중단한 약은 목록에서 빠진다")
		void stoppedExcluded() throws Exception {
			long humira = responseId(patientCreate(patient1Token, humiraBody()));
			patientStop(patient1Token, humira).andExpect(status().isOk());

			guardianList(patient1)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(um1));
		}

		@Test
		@DisplayName("환자2 경로에서는 환자2의 약만 보인다")
		void eachPatientOwnPath() throws Exception {
			setMedicationAccess(patient2Token, "VIEW");

			guardianList(patient2)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(um2))
					.andExpect(jsonPath("$.data[0].dailyDoseCount").value(1));
		}
	}

	// ===== 등록 =====

	@Nested
	@DisplayName("등록 (수정 가능)")
	class Create {

		@BeforeEach
		void edit() throws Exception {
			setMedicationAccess(patient1Token, "EDIT");
		}

		@Test
		@DisplayName("보호자가 등록하면 환자의 약이 되고, 오늘 시작하는 일정의 작성자는 보호자이며 보호자 작성 표시가 나온다 (C3)")
		void createdAsPatientsMedicine() throws Exception {
			long created = responseId(guardianCreate(patient1, humiraBody())
					.andExpect(jsonPath("$.data.medicine.brandName").value("휴미라"))
					.andExpect(jsonPath("$.data.scheduleType").value("INTERVAL"))
					.andExpect(jsonPath("$.data.intervalDays").value(14))
					.andExpect(jsonPath("$.data.dailyDoseCount").value(nullValue()))
					.andExpect(jsonPath("$.data.doseMemo").value("저녁"))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true)));

			Map<String, Object> row = userMedicineRow(created);
			assertThat(longValue(row.get("user_id"))).isEqualTo(patient1);
			assertThat(longValue(row.get("medicine_id"))).isEqualTo(humiraId);
			assertThat(row.get("deleted")).isEqualTo(false);
			List<Map<String, Object>> schedules = schedules(created);
			assertThat(schedules).hasSize(1);
			assertThat(date(schedules.get(0).get("effective_from"))).isEqualTo(today);
			assertThat(schedules.get(0).get("effective_to")).isNull();
			assertThat(longValue(schedules.get(0).get("last_written_by_id"))).isEqualTo(guardian1);

			String patientBody = body(patientList(patient1Token)
					.andExpect(jsonPath("$.data", hasSize(2)))
					.andExpect(jsonPath("$.data[0].id").value(um1))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(false))
					.andExpect(jsonPath("$.data[1].id").value(created))
					.andExpect(jsonPath("$.data[1].writtenByGuardian").value(true)));
			assertThat(body(guardianList(patient1))).isEqualTo(patientBody);
		}

		@Test
		@DisplayName("보호자에게는 복용 약·일정이 생기지 않는다")
		void noGuardianMedicine() throws Exception {
			guardianCreate(patient1, humiraBody()).andExpect(status().isOk());

			assertThat(jdbc.queryForObject("select count(*) from user_medicine where user_id = ?", Integer.class, guardian1))
					.isZero();
			assertThat(activeCount(patient1, humiraId)).isEqualTo(1);
		}

		@Test
		@DisplayName("환자가 이미 먹는 약을 보호자가 등록하면 기존처럼 409이고 DB는 그대로다")
		void duplicateOfPatientMedicine() throws Exception {
			var before = snapshot();

			guardianCreate(patient1, """
					{"medicineId": %d, "scheduleType": "DAILY", "dailyDoseCount": 1}
					""".formatted(pentasaId))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.message").value(MSG_DUPLICATE));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("보호자가 등록한 약을 환자가 다시 등록해도 409다")
		void duplicateOfGuardianMedicine() throws Exception {
			guardianCreate(patient1, humiraBody()).andExpect(status().isOk());
			var before = snapshot();

			patientCreate(patient1Token, humiraBody())
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.message").value(MSG_DUPLICATE));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("환자가 중단한 약은 보호자가 새로 등록할 수 있다")
		void reRegisterStopped() throws Exception {
			patientStop(patient1Token, um1).andExpect(status().isOk());

			long created = responseId(guardianCreate(patient1, """
					{"medicineId": %d, "scheduleType": "DAILY", "dailyDoseCount": 3}
					""".formatted(pentasaId)));

			assertThat(created).isNotEqualTo(um1);
			assertThat(activeCount(patient1, pentasaId)).isEqualTo(1);
			guardianList(patient1)
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(created))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("환자2 경로로 등록하면 환자2의 약이 되고 환자1의 약은 그대로다")
		void createForOtherPatient() throws Exception {
			setMedicationAccess(patient2Token, "EDIT");

			long created = responseId(guardianCreate(patient2, humiraBody()));

			assertThat(longValue(userMedicineRow(created).get("user_id"))).isEqualTo(patient2);
			assertThat(activeCount(patient1, humiraId)).isZero();
		}
	}

	// ===== 수정과 일정 이력 =====

	@Nested
	@DisplayName("수정과 복용 일정 이력 (수정 가능)")
	class Edit {

		@BeforeEach
		void edit() throws Exception {
			setMedicationAccess(patient1Token, "EDIT");
		}

		@Test
		@DisplayName("지난날 시작한 일정을 고치면 이전 일정은 오늘로 닫히고(작성자 그대로) 오늘부터 보호자 작성 일정이 생긴다")
		void closesAndCreates() throws Exception {
			guardianEdit(patient1, um1, DAILY_3)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.id").value(um1))
					.andExpect(jsonPath("$.data.dailyDoseCount").value(3))
					.andExpect(jsonPath("$.data.doseAmount").value(1.5))
					.andExpect(jsonPath("$.data.doseMemo").value("식후"))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));

			List<Map<String, Object>> schedules = schedules(um1);
			assertThat(schedules).hasSize(2);
			Map<String, Object> closed = schedules.get(0);
			assertThat(date(closed.get("effective_from"))).isEqualTo(today.minusDays(SCHEDULE_DAYS_BEFORE));
			assertThat(date(closed.get("effective_to"))).isEqualTo(today);
			assertThat(closed.get("daily_dose_count")).isEqualTo(2);
			assertThat(longValue(closed.get("last_written_by_id"))).isEqualTo(patient1);
			Map<String, Object> current = schedules.get(1);
			assertThat(date(current.get("effective_from"))).isEqualTo(today);
			assertThat(current.get("effective_to")).isNull();
			assertThat(current.get("daily_dose_count")).isEqualTo(3);
			assertThat(longValue(current.get("last_written_by_id"))).isEqualTo(guardian1);

			patientList(patient1Token)
					.andExpect(jsonPath("$.data[0].dailyDoseCount").value(3))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("지난 날짜 화면에는 그때 일정(하루 2회)이, 오늘 화면에는 새 일정(하루 3회)이 보인다")
		void pastDatesKeepOldSchedule() throws Exception {
			guardianEdit(patient1, um1, DAILY_3).andExpect(status().isOk());

			patientDaily(today.minusDays(1), patient1Token)
					.andExpect(jsonPath("$.data.dailyTotalCount").value(2))
					.andExpect(jsonPath("$.data.medicines[0].dailyDoseCount").value(2));
			patientDaily(today, patient1Token)
					.andExpect(jsonPath("$.data.dailyTotalCount").value(3))
					.andExpect(jsonPath("$.data.medicines[0].dailyDoseCount").value(3));
		}

		@Test
		@DisplayName("오늘 시작한 일정을 고치면 새 행 없이 그 일정을 덮어쓰고 작성자가 보호자로 바뀐다")
		void sameDayOverwrites() throws Exception {
			jdbc.update("update medication_schedule set effective_from = ? where user_medicine_id = ?", today, um1);
			Long scheduleId = longValue(schedules(um1).get(0).get("id"));

			guardianEdit(patient1, um1, DAILY_3).andExpect(status().isOk());

			List<Map<String, Object>> schedules = schedules(um1);
			assertThat(schedules).hasSize(1);
			assertThat(longValue(schedules.get(0).get("id"))).isEqualTo(scheduleId);
			assertThat(schedules.get(0).get("daily_dose_count")).isEqualTo(3);
			assertThat(schedules.get(0).get("effective_to")).isNull();
			assertThat(longValue(schedules.get(0).get("last_written_by_id"))).isEqualTo(guardian1);
		}

		@Test
		@DisplayName("보호자가 고친 뒤 같은 날 환자가 다시 고치면 일정은 늘지 않고 보호자 작성 표시가 사라진다 (Q13)")
		void patientEditClearsMark() throws Exception {
			guardianEdit(patient1, um1, DAILY_3).andExpect(status().isOk());

			patientEdit(patient1Token, um1, """
					{"scheduleType": "DAILY", "dailyDoseCount": 4}
					""").andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			List<Map<String, Object>> schedules = schedules(um1);
			assertThat(schedules).hasSize(2);
			assertThat(schedules.get(1).get("daily_dose_count")).isEqualTo(4);
			assertThat(longValue(schedules.get(1).get("last_written_by_id"))).isEqualTo(patient1);
			guardianList(patient1).andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("환자가 고친 일정을 보호자가 다시 고치면 다시 보호자 작성이 된다 (Q13)")
		void guardianEditAgain() throws Exception {
			guardianEdit(patient1, um1, DAILY_3).andExpect(status().isOk());
			patientEdit(patient1Token, um1, """
					{"scheduleType": "DAILY", "dailyDoseCount": 4}
					""").andExpect(status().isOk());

			guardianEdit(patient1, um1, """
					{"scheduleType": "AS_NEEDED"}
					""").andExpect(status().isOk())
					.andExpect(jsonPath("$.data.scheduleType").value("AS_NEEDED"))
					.andExpect(jsonPath("$.data.dailyDoseCount").value(nullValue()))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));

			assertThat(schedules(um1)).hasSize(2);
			assertThat(longValue(schedules(um1).get(1).get("last_written_by_id"))).isEqualTo(guardian1);
			patientList(patient1Token).andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("연결을 해제해도 보호자 작성 표시는 남는다 (4.4, Q14)")
		void markStaysAfterDisconnect() throws Exception {
			guardianEdit(patient1, um1, DAILY_3).andExpect(status().isOk());

			perform(delete("/api/my-guardian"), patient1Token).andExpect(status().isOk());

			patientList(patient1Token).andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("환자2 경로로 고치면 환자2의 일정만 바뀌고 환자1의 일정은 그대로다")
		void editForOtherPatient() throws Exception {
			setMedicationAccess(patient2Token, "EDIT");
			List<Map<String, Object>> patient1Schedules = schedules(um1);

			guardianEdit(patient2, um2, DAILY_3).andExpect(status().isOk());

			assertThat(schedules(um2)).hasSize(2);
			assertThat(longValue(schedules(um2).get(1).get("last_written_by_id"))).isEqualTo(guardian1);
			assertThat(schedules(um1)).isEqualTo(patient1Schedules);
		}
	}

	// ===== 중단 =====

	@Nested
	@DisplayName("중단 (수정 가능)")
	class Stop {

		@BeforeEach
		void edit() throws Exception {
			setMedicationAccess(patient1Token, "EDIT");
		}

		@Test
		@DisplayName("보호자가 중단하면 삭제 표시가 되고 현재 일정이 오늘로 닫히며(작성자 그대로) 목록에서 빠진다")
		void stopsAndClosesSchedule() throws Exception {
			guardianStop(patient1, um1)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andExpect(jsonPath("$.data").value(nullValue()));

			Map<String, Object> row = userMedicineRow(um1);
			assertThat(row.get("deleted")).isEqualTo(true);
			assertThat(row.get("deleted_at")).isNotNull();
			List<Map<String, Object>> schedules = schedules(um1);
			assertThat(schedules).hasSize(1);
			assertThat(date(schedules.get(0).get("effective_to"))).isEqualTo(today);
			assertThat(longValue(schedules.get(0).get("last_written_by_id"))).isEqualTo(patient1);
			patientList(patient1Token).andExpect(jsonPath("$.data", hasSize(0)));
			guardianList(patient1).andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("중단해도 복용 기록은 남는다")
		void logsRemain() throws Exception {
			perform(post("/api/record/medication/%d/%s/1/toggle".formatted(um1, today)), patient1Token)
					.andExpect(jsonPath("$.data.taken").value(true));
			var logs = jdbc.queryForList("select * from medication_log order by id");

			guardianStop(patient1, um1).andExpect(status().isOk());

			assertThat(jdbc.queryForList("select * from medication_log order by id")).isEqualTo(logs);
			patientDaily(today, patient1Token)
					.andExpect(jsonPath("$.data.medicines[0].stopped").value(true))
					.andExpect(jsonPath("$.data.medicines[0].takenDoses").value(contains(1)));
		}

		@Test
		@DisplayName("중단한 약은 다시 중단하거나 고칠 수 없다 (기존 복용 약 404, DB 그대로)")
		void stoppedCannotChange() throws Exception {
			guardianStop(patient1, um1).andExpect(status().isOk());
			var before = snapshot();

			expectNotFound(guardianStop(patient1, um1), MSG_USER_MEDICINE_NOT_FOUND);
			expectNotFound(guardianEdit(patient1, um1, DAILY_3), MSG_USER_MEDICINE_NOT_FOUND);

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("환자2 경로로 중단하면 환자2의 약만 중단된다")
		void stopForOtherPatient() throws Exception {
			setMedicationAccess(patient2Token, "EDIT");

			guardianStop(patient2, um2).andExpect(status().isOk());

			assertThat(userMedicineRow(um2).get("deleted")).isEqualTo(true);
			assertThat(userMedicineRow(um1).get("deleted")).isEqualTo(false);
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
		@DisplayName("비활성 약·없는 약은 등록할 수 없다 (약 404, DB 그대로)")
		void inactiveOrMissingMedicine() throws Exception {
			long inactive = inactiveMedicine();
			var before = snapshot();

			expectNotFound(guardianCreate(patient1, medicineBody(inactive)), MSG_MEDICINE_NOT_FOUND);
			expectNotFound(guardianCreate(patient1, medicineBody(999999)), MSG_MEDICINE_NOT_FOUND);

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("제형에 맞지 않는 복용량은 등록·수정 모두 400이고 DB는 그대로다")
		void invalidDoseAmount() throws Exception {
			var before = snapshot();

			expectBadRequest(guardianCreate(patient1, """
					{"medicineId": %d, "scheduleType": "DAILY", "dailyDoseCount": 1, "doseAmount": 1.2}
					""".formatted(imuranId)), MSG_INVALID_DOSE_AMOUNT);
			expectBadRequest(guardianEdit(patient1, um1, """
					{"scheduleType": "DAILY", "dailyDoseCount": 1, "doseAmount": 1.2}
					"""), MSG_INVALID_DOSE_AMOUNT);

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("환자1 경로에 환자2의 약 id를 넣으면 기존 복용 약 404이고 환자2의 약은 그대로다")
		void otherPatientsMedicine() throws Exception {
			setMedicationAccess(patient2Token, "EDIT");
			var before = snapshot();

			expectNotFound(guardianEdit(patient1, um2, DAILY_3), MSG_USER_MEDICINE_NOT_FOUND);
			expectNotFound(guardianStop(patient1, um2), MSG_USER_MEDICINE_NOT_FOUND);

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("없는 약 id는 기존 복용 약 404이고 DB는 그대로다")
		void missingUserMedicine() throws Exception {
			var before = snapshot();

			expectNotFound(guardianEdit(patient1, Long.MAX_VALUE, DAILY_3), MSG_USER_MEDICINE_NOT_FOUND);
			expectNotFound(guardianStop(patient1, Long.MAX_VALUE), MSG_USER_MEDICINE_NOT_FOUND);

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {"PRIVATE", "VIEW"})
		@DisplayName("수정 가능이 아니면 중복·비활성 약·복용량·남의 약·없는 약 오류도 404·G007이다 (권한 검사가 먼저)")
		void validationHiddenWithoutEdit(String level) throws Exception {
			setMedicationAccess(patient1Token, level);
			setMedicationAccess(patient2Token, "EDIT");
			long inactive = inactiveMedicine();
			var before = snapshot();

			expectAccessDenied(guardianCreate(patient1, """
					{"medicineId": %d, "scheduleType": "DAILY", "dailyDoseCount": 1}
					""".formatted(pentasaId)));                                                     // 중복
			expectAccessDenied(guardianCreate(patient1, medicineBody(inactive)));                    // 비활성 약
			expectAccessDenied(guardianCreate(patient1, """
					{"medicineId": %d, "scheduleType": "DAILY", "dailyDoseCount": 1, "doseAmount": 1.2}
					""".formatted(imuranId)));                                                      // 복용량
			expectAccessDenied(guardianEdit(patient1, um2, DAILY_3));                                // 남의 약
			expectAccessDenied(guardianStop(patient1, um2));
			expectAccessDenied(guardianEdit(patient1, Long.MAX_VALUE, DAILY_3));                     // 없는 약
			expectAccessDenied(guardianStop(patient1, Long.MAX_VALUE));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("수정 가능이 아니면 중단한 약의 수정·중단도 404·G007이다")
		void stoppedHiddenWithoutEdit() throws Exception {
			patientStop(patient1Token, um1).andExpect(status().isOk());
			setMedicationAccess(patient1Token, "VIEW");

			expectAccessDenied(guardianEdit(patient1, um1, DAILY_3));
			expectAccessDenied(guardianStop(patient1, um1));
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
		@DisplayName("공개 범위를 수정 가능에서 보기만으로 줄이면 다음 요청부터 등록·수정·중단이 막힌다")
		void narrowedImmediately() throws Exception {
			guardianEdit(patient1, um1, DAILY_3).andExpect(status().isOk());

			setMedicationAccess(patient1Token, "VIEW");

			var before = snapshot();
			expectAccessDenied(call(Endpoint.CREATE, patient1, guardian1Token));
			expectAccessDenied(call(Endpoint.EDIT, patient1, guardian1Token));
			expectAccessDenied(call(Endpoint.DELETE, patient1, guardian1Token));
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());
			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("공개 범위를 비공개로 줄이면 다음 요청부터 목록도 막힌다")
		void narrowedToPrivate() throws Exception {
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());

			setMedicationAccess(patient1Token, "PRIVATE");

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
		@DisplayName("토큰 없이 부르면 401이고 DB는 그대로다")
		void noToken() throws Exception {
			var before = snapshot();

			for (Endpoint endpoint : Endpoint.values()) {
				mockMvc.perform(endpoint.builder.apply(GuardianUserMedicineTest.this, medicinesPath(patient1)))
						.andExpect(status().isUnauthorized());
			}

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

			// 깨진 JSON, 없는 복용 방식
			expectBadRequest(guardianCreate(patient1, "{\"medicineId\": "), MSG_BAD_REQUEST);
			expectBadRequest(guardianEdit(patient1, um1, "{\"scheduleType\": "), MSG_BAD_REQUEST);
			expectBadRequest(guardianCreate(patient1, """
					{"medicineId": %d, "scheduleType": "WEEKLY"}
					""".formatted(humiraId)), MSG_BAD_REQUEST);
			// 요청 DTO 검증 (기존 문구)
			expectBadRequest(guardianCreate(patient1, """
					{"scheduleType": "AS_NEEDED"}
					"""), "약을 선택해주세요.");
			expectBadRequest(guardianCreate(patient1, """
					{"medicineId": %d, "scheduleType": "DAILY", "dailyDoseCount": 7}
					""".formatted(imuranId)), "하루 복용 횟수는 1~6회입니다.");
			expectBadRequest(guardianEdit(patient1, um1, "{}"), "복용 방식은 필수입니다.");
			expectBadRequest(guardianEdit(patient1, um1, """
					{"scheduleType": "AS_NEEDED", "dailyDoseCount": 3}
					"""), "하루 복용 횟수는 매일 먹는 약에만 입력할 수 있습니다.");
			expectBadRequest(guardianEdit(patient1, um1, """
					{"scheduleType": "INTERVAL"}
					"""), "투여 간격을 입력해주세요.");
			expectBadRequest(guardianEdit(patient1, um1, """
					{"scheduleType": "AS_NEEDED", "doseMemo": "%s"}
					""".formatted("가".repeat(21))), "복용 메모는 20자 이하로 입력해주세요.");
			// 경로의 약 id 형식 오류
			expectBadRequest(perform(put(medicinesPath(patient1) + "/abc").contentType(MediaType.APPLICATION_JSON)
					.content(DAILY_3), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(delete(medicinesPath(patient1) + "/abc"), guardian1Token), MSG_BAD_REQUEST);
			// 환자 id 형식 오류
			String badPath = "/api/guardian/patients/abc/medicines";
			expectBadRequest(perform(request(HttpMethod.GET, badPath), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(request(HttpMethod.POST, badPath).contentType(MediaType.APPLICATION_JSON)
					.content(humiraBody()), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(request(HttpMethod.PUT, badPath + "/" + um1).contentType(MediaType.APPLICATION_JSON)
					.content(DAILY_3), guardian1Token), MSG_BAD_REQUEST);
			expectBadRequest(perform(request(HttpMethod.DELETE, badPath + "/" + um1), guardian1Token), MSG_BAD_REQUEST);

			assertThat(snapshot()).isEqualTo(before);
		}
	}

	// ===== 동시 요청 =====

	@Nested
	@DisplayName("동시 요청 - 환자와 보호자가 같은 약을 동시에 다뤄도 500 없이 일정·활성 약을 지킨다 (5.4, C6)")
	class Concurrent {

		@BeforeEach
		void edit() throws Exception {
			setMedicationAccess(patient1Token, "EDIT");
		}

		/** 요청을 한꺼번에 보내고 상태 코드를 보낸 순서대로 모은다. */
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

		private static String daily(int count) {
			return """
					{"scheduleType": "DAILY", "dailyDoseCount": %d}
					""".formatted(count);
		}

		@RepeatedTest(value = 3, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("지난날 시작한 일정을 환자 3번·보호자 3번 동시에 고쳐도 모두 200이고 현재 일정은 1개다")
		void concurrentEdits() throws Exception {
			List<Callable<ResultActions>> requests = new ArrayList<>();
			for (int i = 1; i <= 3; i++) {
				int count = i;
				requests.add(() -> patientEdit(patient1Token, um1, daily(count)));
				requests.add(() -> guardianEdit(patient1, um1, daily(count + 3)));
			}

			List<Integer> statuses = runConcurrently(requests);

			assertThat(statuses).containsOnly(200);
			assertThat(currentScheduleCount(um1)).isEqualTo(1);
			List<Map<String, Object>> schedules = schedules(um1);
			assertThat(schedules).hasSize(2);   // 닫힌 이전 일정 1개 + 오늘 시작한 일정 1개
			assertThat(date(schedules.get(0).get("effective_to"))).isEqualTo(today);
			// 그 뒤에도 이 약의 수정·목록·체크가 깨지지 않는다
			patientEdit(patient1Token, um1, daily(2)).andExpect(status().isOk());
			guardianList(patient1).andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(1)));
			perform(post("/api/record/medication/%d/%s/1/toggle".formatted(um1, today)), patient1Token)
					.andExpect(status().isOk());
		}

		@RepeatedTest(value = 3, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("같은 약을 환자 3번·보호자 3번 동시에 등록해도 활성 약은 1개이고, 나머지는 409다")
		void concurrentCreates() throws Exception {
			List<Callable<ResultActions>> requests = new ArrayList<>();
			for (int i = 0; i < 3; i++) {
				requests.add(() -> patientCreate(patient1Token, humiraBody()));
				requests.add(() -> guardianCreate(patient1, humiraBody()));
			}

			List<Integer> statuses = runConcurrently(requests);

			assertThat(statuses).allMatch(s -> s == 200 || s == 409);
			assertThat(statuses).filteredOn(s -> s == 200).hasSize(1);
			assertThat(activeCount(patient1, humiraId)).isEqualTo(1);
			assertThat(jdbc.queryForObject("""
					select count(*) from medication_schedule s join user_medicine um on s.user_medicine_id = um.id
					where um.user_id = ? and um.medicine_id = ?""", Integer.class, patient1, humiraId)).isEqualTo(1);
		}

		@RepeatedTest(value = 3, name = "{displayName} {currentRepetition}/{totalRepetitions}")
		@DisplayName("중단과 수정이 동시에 와도 중단한 약에 열린 일정이 남지 않는다")
		void concurrentStopAndEdits() throws Exception {
			List<Callable<ResultActions>> requests = new ArrayList<>();
			requests.add(() -> guardianStop(patient1, um1));
			requests.add(() -> patientStop(patient1Token, um1));
			for (int i = 1; i <= 2; i++) {
				int count = i;
				requests.add(() -> patientEdit(patient1Token, um1, daily(count)));
				requests.add(() -> guardianEdit(patient1, um1, daily(count + 2)));
			}

			List<Integer> statuses = runConcurrently(requests);

			assertThat(statuses).allMatch(s -> s == 200 || s == 404);
			assertThat(statuses.subList(0, 2)).containsExactlyInAnyOrder(200, 404);   // 중단은 한 번만 된다
			assertThat(userMedicineRow(um1).get("deleted")).isEqualTo(true);
			assertThat(currentScheduleCount(um1)).isZero();
			patientList(patient1Token).andExpect(jsonPath("$.data", hasSize(0)));
		}
	}
}
