package com.gutlog.domain.guardian.access;

import com.gutlog.domain.guardian.link.entity.GuardianAccess;
import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;
import com.gutlog.domain.guardian.link.repository.GuardianCodeAttemptRepository;
import com.gutlog.domain.guardian.link.repository.GuardianInviteCodeRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkHistoryRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.guardian.link.repository.GuardianShareConsentRepository;
import com.gutlog.domain.record.bowel.repository.BowelRecordRepository;
import com.gutlog.domain.record.meal.repository.FoodRepository;
import com.gutlog.domain.record.meal.repository.MealFoodRepository;
import com.gutlog.domain.record.meal.repository.MealRecordRepository;
import com.gutlog.domain.record.medication.entity.DosageForm;
import com.gutlog.domain.record.medication.repository.MedicationLogRepository;
import com.gutlog.domain.record.medication.repository.MedicationScheduleRepository;
import com.gutlog.domain.record.medication.repository.MedicineRepository;
import com.gutlog.domain.record.medication.repository.UserMedicineRepository;
import com.gutlog.domain.record.sleep.repository.SleepRecordRepository;
import com.gutlog.domain.record.weight.repository.WeightRecordRepository;
import com.gutlog.domain.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
 * 보호자의 환자 기록 API 24개 전체 권한 통합 테스트 (G15, design.md 3.3, 4.3, Q8, Q9).
 *
 * - G10~G14의 종류별 테스트가 각 기능의 세부 동작을 본다면, 이 테스트는 모든 API를 한 표로 놓고 권한만 본다.
 * - 환자1·환자2는 보호자1과, 환자3은 보호자2와 연결되어 있다.
 *   환자1과 환자2는 "같은 보호자에게 연결된 두 환자", 환자3은 "보호자1과 연결되지 않은 환자"다.
 * - 세 환자는 각자 식사 1개, 배변 1개, 오늘 체중·수면, 펜타사(하루 2회, 오늘 1회차 체크)를 가진다.
 * - 막혔는지는 응답(404, G007 문구, data null)과 기록 테이블 전체 스냅숏이 그대로인지로 확인한다.
 * - 연결·공개 범위 변경·해제는 실제 API로 하고, 토큰은 다시 받지 않는다. 권한이 토큰이 아니라 DB에서 읽히는지 보기 위해서다.
 * - 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 * - "오늘"은 서버의 Clock 기준이다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GuardianPermissionMatrixTest {

	private static final String MSG_ACCESS_NOT_FOUND = "기록을 찾을 수 없습니다.";
	private static final String MSG_MEAL_NOT_FOUND = "식사 기록을 찾을 수 없습니다.";
	private static final String MSG_BOWEL_NOT_FOUND = "배변 기록을 찾을 수 없습니다.";
	private static final String MSG_WEIGHT_NOT_FOUND = "체중 기록을 찾을 수 없습니다.";
	private static final String MSG_SLEEP_NOT_FOUND = "수면 기록을 찾을 수 없습니다.";
	private static final String MSG_USER_MEDICINE_NOT_FOUND = "복용 약을 찾을 수 없습니다.";

	/** 내 약 수정 요청: 하루 3회 */
	private static final String DAILY_3 = """
			{"scheduleType": "DAILY", "dailyDoseCount": 3, "doseAmount": 1.5, "doseMemo": "식후"}
			""";

	/** 스냅숏을 뜨는 기록 테이블. 지울 때는 이 역순이 아니라 cleanUp의 순서를 따른다 */
	private static final List<String> RECORD_TABLES = List.of(
			"meal_record", "meal_food", "food", "bowel_record", "weight_record", "sleep_record",
			"user_medicine", "medication_schedule", "medication_log");

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;
	@Autowired Clock clock;

	@Autowired UserRepository userRepository;
	@Autowired GuardianInviteCodeRepository inviteCodeRepository;
	@Autowired GuardianLinkRepository linkRepository;
	@Autowired GuardianLinkHistoryRepository historyRepository;
	@Autowired GuardianShareConsentRepository consentRepository;
	@Autowired GuardianCodeAttemptRepository attemptRepository;
	@Autowired MealRecordRepository mealRecordRepository;
	@Autowired MealFoodRepository mealFoodRepository;
	@Autowired FoodRepository foodRepository;
	@Autowired BowelRecordRepository bowelRecordRepository;
	@Autowired WeightRecordRepository weightRecordRepository;
	@Autowired SleepRecordRepository sleepRecordRepository;
	@Autowired MedicineRepository medicineRepository;
	@Autowired UserMedicineRepository userMedicineRepository;
	@Autowired MedicationScheduleRepository medicationScheduleRepository;
	@Autowired MedicationLogRepository medicationLogRepository;

	private LocalDate today;

	private String guardian1Token;
	private String guardian2Token;
	private long guardian1;

	private long pentasaId;
	private long humiraId;

	private Patient patient1;
	private Patient patient2;
	private Patient patient3;

	/** 환자 한 명과 그 환자가 직접 쓴 기록 id */
	record Patient(long id, String token, long mealId, long bowelId, long userMedicineId) {

		String base() {
			return "/api/guardian/patients/" + id;
		}
	}

	/** 공개 범위 칸 5개. key는 PUT /api/my-guardian/access 본문의 이름이다 */
	enum Kind {
		MEAL("meal", "식사"),
		BOWEL("bowel", "배변"),
		MEDICATION("medication", "복약"),
		WEIGHT("weight", "체중"),
		SLEEP("sleep", "수면");

		final String key;
		final String label;

		Kind(String key, String label) {
			this.key = key;
			this.label = label;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	/**
	 * 보호자의 환자 기록 API 24개 (design.md 3.3). needsEdit는 EDIT가 있어야 하는 요청인지다.
	 * 단건·수정·삭제·체크는 그 환자 자신의 기록을 대상으로 한다.
	 */
	enum Endpoint {
		MEAL_LIST(Kind.MEAL, false, "식사 기간 조회", (t, p) -> get(p.base() + "/record/meal")
				.param("from", t.today.toString()).param("to", t.today.toString())),
		MEAL_GET(Kind.MEAL, false, "식사 단건 조회", (t, p) -> get(p.base() + "/record/meal/" + p.mealId())),
		MEAL_CREATE(Kind.MEAL, true, "식사 등록", (t, p) -> post(p.base() + "/record/meal")
				.contentType(MediaType.APPLICATION_JSON).content(mealJson(t.today, "죽"))),
		MEAL_UPDATE(Kind.MEAL, true, "식사 수정", (t, p) -> put(p.base() + "/record/meal/" + p.mealId())
				.contentType(MediaType.APPLICATION_JSON).content(mealJson(t.today, "죽", "사과"))),
		MEAL_DELETE(Kind.MEAL, true, "식사 삭제", (t, p) -> delete(p.base() + "/record/meal/" + p.mealId())),
		MEAL_FOODS(Kind.MEAL, true, "음식 목록", (t, p) -> get(p.base() + "/record/meal/foods")),

		BOWEL_LIST(Kind.BOWEL, false, "배변 기간 조회", (t, p) -> get(p.base() + "/record/bowel")
				.param("from", t.today.toString()).param("to", t.today.toString())),
		BOWEL_GET(Kind.BOWEL, false, "배변 단건 조회", (t, p) -> get(p.base() + "/record/bowel/" + p.bowelId())),
		BOWEL_CREATE(Kind.BOWEL, true, "배변 등록", (t, p) -> post(p.base() + "/record/bowel")
				.contentType(MediaType.APPLICATION_JSON).content(bowelJson(t.today, "TYPE_6", 7))),
		BOWEL_UPDATE(Kind.BOWEL, true, "배변 수정", (t, p) -> put(p.base() + "/record/bowel/" + p.bowelId())
				.contentType(MediaType.APPLICATION_JSON).content(bowelJson(t.today, "TYPE_6", 7))),
		BOWEL_DELETE(Kind.BOWEL, true, "배변 삭제", (t, p) -> delete(p.base() + "/record/bowel/" + p.bowelId())),

		WEIGHT_LIST(Kind.WEIGHT, false, "체중 기간 조회", (t, p) -> get(p.base() + "/record/weight")
				.param("from", t.today.toString()).param("to", t.today.toString())),
		WEIGHT_SAVE(Kind.WEIGHT, true, "체중 등록·수정", (t, p) -> put(p.base() + "/record/weight/" + t.today)
				.contentType(MediaType.APPLICATION_JSON).content(weightJson("61.3"))),
		WEIGHT_DELETE(Kind.WEIGHT, true, "체중 삭제", (t, p) -> delete(p.base() + "/record/weight/" + t.today)),

		SLEEP_LIST(Kind.SLEEP, false, "수면 기간 조회", (t, p) -> get(p.base() + "/record/sleep")
				.param("from", t.today.toString()).param("to", t.today.toString())),
		SLEEP_SAVE(Kind.SLEEP, true, "수면 등록·수정", (t, p) -> put(p.base() + "/record/sleep/" + t.today)
				.contentType(MediaType.APPLICATION_JSON).content(sleepJson("450"))),
		SLEEP_DELETE(Kind.SLEEP, true, "수면 삭제", (t, p) -> delete(p.base() + "/record/sleep/" + t.today)),

		MEDICATION_DAILY(Kind.MEDICATION, false, "복약 날짜별 조회", (t, p) -> get(p.base() + "/record/medication/daily")
				.param("date", t.today.toString())),
		MEDICATION_LIST(Kind.MEDICATION, false, "복약 기간 조회", (t, p) -> get(p.base() + "/record/medication")
				.param("from", t.today.toString()).param("to", t.today.toString())),
		MEDICATION_TOGGLE(Kind.MEDICATION, true, "복용 체크", (t, p) -> post(p.base()
				+ "/record/medication/%d/%s/%d/toggle".formatted(p.userMedicineId(), t.today, 2))),

		MEDICINE_LIST(Kind.MEDICATION, false, "내 약 목록", (t, p) -> get(p.base() + "/medicines")),
		MEDICINE_CREATE(Kind.MEDICATION, true, "내 약 등록", (t, p) -> post(p.base() + "/medicines")
				.contentType(MediaType.APPLICATION_JSON).content(intervalBody(t.humiraId))),
		MEDICINE_EDIT(Kind.MEDICATION, true, "내 약 수정", (t, p) -> put(p.base() + "/medicines/" + p.userMedicineId())
				.contentType(MediaType.APPLICATION_JSON).content(DAILY_3)),
		MEDICINE_STOP(Kind.MEDICATION, true, "내 약 중단", (t, p) -> delete(p.base() + "/medicines/" + p.userMedicineId()));

		final Kind kind;
		final boolean needsEdit;
		final String label;
		final BiFunction<GuardianPermissionMatrixTest, Patient, MockHttpServletRequestBuilder> builder;

		Endpoint(Kind kind, boolean needsEdit, String label,
				 BiFunction<GuardianPermissionMatrixTest, Patient, MockHttpServletRequestBuilder> builder) {
			this.kind = kind;
			this.needsEdit = needsEdit;
			this.label = label;
			this.builder = builder;
		}

		/** 이 API의 종류가 level일 때 허용되는지. EDIT는 VIEW의 조회도 할 수 있다 (3.3) */
		boolean allowedAt(GuardianAccess level) {
			return level == GuardianAccess.EDIT || (level == GuardianAccess.VIEW && !needsEdit);
		}

		@Override
		public String toString() {
			return label;
		}
	}

	/**
	 * 기록 id를 경로에 받는 API 9개. 경로의 환자와 기록 주인을 따로 넣을 수 있다.
	 * notFoundMessage는 남의 기록 id를 넣었을 때 나와야 하는 각 기록 종류의 기존 404 문구다.
	 */
	enum IdEndpoint {
		MEAL_GET("식사 단건 조회", MSG_MEAL_NOT_FOUND, (t, path, owner) -> get(path.base() + "/record/meal/" + owner.mealId())),
		MEAL_UPDATE("식사 수정", MSG_MEAL_NOT_FOUND, (t, path, owner) -> put(path.base() + "/record/meal/" + owner.mealId())
				.contentType(MediaType.APPLICATION_JSON).content(mealJson(t.today, "죽"))),
		MEAL_DELETE("식사 삭제", MSG_MEAL_NOT_FOUND, (t, path, owner) -> delete(path.base() + "/record/meal/" + owner.mealId())),
		BOWEL_GET("배변 단건 조회", MSG_BOWEL_NOT_FOUND, (t, path, owner) -> get(path.base() + "/record/bowel/" + owner.bowelId())),
		BOWEL_UPDATE("배변 수정", MSG_BOWEL_NOT_FOUND, (t, path, owner) -> put(path.base() + "/record/bowel/" + owner.bowelId())
				.contentType(MediaType.APPLICATION_JSON).content(bowelJson(t.today, "TYPE_6", 7))),
		BOWEL_DELETE("배변 삭제", MSG_BOWEL_NOT_FOUND, (t, path, owner) -> delete(path.base() + "/record/bowel/" + owner.bowelId())),
		MEDICATION_TOGGLE("복용 체크", MSG_USER_MEDICINE_NOT_FOUND, (t, path, owner) -> post(path.base()
				+ "/record/medication/%d/%s/%d/toggle".formatted(owner.userMedicineId(), t.today, 2))),
		MEDICINE_EDIT("내 약 수정", MSG_USER_MEDICINE_NOT_FOUND, (t, path, owner) -> put(path.base() + "/medicines/" + owner.userMedicineId())
				.contentType(MediaType.APPLICATION_JSON).content(DAILY_3)),
		MEDICINE_STOP("내 약 중단", MSG_USER_MEDICINE_NOT_FOUND, (t, path, owner) -> delete(path.base() + "/medicines/" + owner.userMedicineId()));

		final String label;
		final String notFoundMessage;
		final IdRequest builder;

		IdEndpoint(String label, String notFoundMessage, IdRequest builder) {
			this.label = label;
			this.notFoundMessage = notFoundMessage;
			this.builder = builder;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	@FunctionalInterface
	interface IdRequest {
		MockHttpServletRequestBuilder build(GuardianPermissionMatrixTest t, Patient path, Patient owner);
	}

	/** 남의 기록 id를 넣는 방향 */
	enum Direction {
		P1_PATH_P2_RECORD("환자1 경로에 환자2(같은 보호자)의 기록"),
		P2_PATH_P1_RECORD("환자2 경로에 환자1(같은 보호자)의 기록"),
		P1_PATH_P3_RECORD("환자1 경로에 환자3(연결 안 됨)의 기록");

		final String label;

		Direction(String label) {
			this.label = label;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	@BeforeEach
	void setUp() throws Exception {
		today = LocalDate.now(clock);
		pentasaId = medicineId("메살라진", "펜타사", DosageForm.TABLET);
		humiraId = medicineId("아달리무맙", "휴미라", DosageForm.SC_INJECTION);

		guardian1Token = signupAndLogin("guardian1", "보호자1", "GUARDIAN");
		guardian2Token = signupAndLogin("guardian2", "보호자2", "GUARDIAN");
		guardian1 = id("guardian1");

		patient1 = preparePatient("patient1", "환자1", "밥", 60.0, 420);
		patient2 = preparePatient("patient2", "환자2", "빵", 50.0, 480);
		patient3 = preparePatient("patient3", "환자3", "국수", 70.0, 360);

		link(patient1.token(), guardian1Token);
		link(patient2.token(), guardian1Token);
		link(patient3.token(), guardian2Token);
	}

	@AfterEach
	void cleanUp() {
		medicationLogRepository.deleteAllInBatch();
		medicationScheduleRepository.deleteAllInBatch();   // 일정이 복용 약을 가리키므로 먼저 지운다
		userMedicineRepository.deleteAllInBatch();
		mealFoodRepository.deleteAllInBatch();
		foodRepository.deleteAllInBatch();
		mealRecordRepository.deleteAllInBatch();
		bowelRecordRepository.deleteAllInBatch();
		weightRecordRepository.deleteAllInBatch();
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

	/** 환자를 가입시키고, 환자 본인 API로 식사·배변·오늘 체중·수면·펜타사(하루 2회, 오늘 1회차 체크)를 만든다 */
	private Patient preparePatient(String username, String nickname, String food, double weight, int sleepMinutes)
			throws Exception {
		String token = signupAndLogin(username, nickname, "PATIENT");
		long mealId = idOf(perform(post("/api/record/meal").contentType(MediaType.APPLICATION_JSON)
				.content(mealJson(today, food)), token));
		long bowelId = idOf(perform(post("/api/record/bowel").contentType(MediaType.APPLICATION_JSON)
				.content(bowelJson(today, "TYPE_4", 2)), token));
		perform(put("/api/record/weight/" + today).contentType(MediaType.APPLICATION_JSON)
				.content(weightJson(String.valueOf(weight))), token).andExpect(status().isOk());
		perform(put("/api/record/sleep/" + today).contentType(MediaType.APPLICATION_JSON)
				.content(sleepJson(String.valueOf(sleepMinutes))), token).andExpect(status().isOk());
		long userMedicineId = idOf(perform(post("/api/my-medicines").contentType(MediaType.APPLICATION_JSON).content("""
				{"medicineId": %d, "scheduleType": "DAILY", "dailyDoseCount": 2}
				""".formatted(pentasaId)), token));
		perform(post("/api/record/medication/%d/%s/%d/toggle".formatted(userMedicineId, today, 1)), token)
				.andExpect(status().isOk());
		return new Patient(id(username), token, mealId, bowelId, userMedicineId);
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

	/** 환자가 target 종류는 targetLevel로, 나머지 4종은 others로 바꾼다 */
	private void setAccess(Patient patient, Kind target, GuardianAccess targetLevel, GuardianAccess others) throws Exception {
		Map<Kind, GuardianAccess> levels = new LinkedHashMap<>();
		for (Kind kind : Kind.values()) {
			levels.put(kind, kind == target ? targetLevel : others);
		}
		putAccess(patient, levels);
	}

	/** 환자가 5종을 모두 level로 바꾼다 */
	private void setAllAccess(Patient patient, GuardianAccess level) throws Exception {
		setAccess(patient, Kind.MEAL, level, level);
	}

	private void putAccess(Patient patient, Map<Kind, GuardianAccess> levels) throws Exception {
		String json = levels.entrySet().stream()
				.map(e -> "\"%s\": \"%s\"".formatted(e.getKey().key, e.getValue().name()))
				.collect(Collectors.joining(", ", "{", "}"));
		perform(put("/api/my-guardian/access").contentType(MediaType.APPLICATION_JSON).content(json), patient.token())
				.andExpect(status().isOk());
	}

	private long id(String username) {
		return userRepository.findByUsername(username).orElseThrow().getId();
	}

	private long medicineId(String genericName, String brandName, DosageForm form) {
		return medicineRepository.findByGenericNameAndBrandNameAndDosageForm(genericName, brandName, form).orElseThrow().getId();
	}

	private static String mealJson(LocalDate date, String... foods) {
		String list = Arrays.stream(foods).map(f -> "\"" + f + "\"").collect(Collectors.joining(", "));
		return "{\"eatenAt\": \"%sT00:00:00\", \"foods\": [%s]}".formatted(date, list);
	}

	private static String bowelJson(LocalDate date, String condition, int painLevel) {
		return "{\"bowelAt\": \"%sT00:00:00\", \"bleeding\": false, \"bowelCondition\": \"%s\", \"painLevel\": %d}"
				.formatted(date, condition, painLevel);
	}

	private static String weightJson(String weight) {
		return "{\"weight\": " + weight + "}";
	}

	private static String sleepJson(String minutes) {
		return "{\"sleepMinutes\": " + minutes + "}";
	}

	/** 내 약 등록 요청: 2주 간격 주사 */
	private static String intervalBody(long medicineId) {
		return """
				{"medicineId": %d, "scheduleType": "INTERVAL", "intervalDays": 14, "doseMemo": "저녁"}
				""".formatted(medicineId);
	}

	private ResultActions perform(MockHttpServletRequestBuilder builder, String token) throws Exception {
		return mockMvc.perform(builder.header("Authorization", token));
	}

	/** 보호자1이 patient의 경로로 endpoint를 부른다 */
	private ResultActions call(Endpoint endpoint, Patient patient) throws Exception {
		return perform(endpoint.builder.apply(this, patient), guardian1Token);
	}

	private static long idOf(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	private static void expectOk(ResultActions result) throws Exception {
		result.andExpect(status().isOk())
				.andExpect(jsonPath("$.success").value(true));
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
				.andExpect(jsonPath("$.message").value(message))
				.andExpect(jsonPath("$.data").value(nullValue()));
	}

	/** 기록 테이블 전체의 모든 행 */
	private Map<String, List<Map<String, Object>>> snapshot() {
		Map<String, List<Map<String, Object>>> tables = new LinkedHashMap<>();
		for (String table : RECORD_TABLES) {
			tables.put(table, jdbc.queryForList("select * from " + table + " order by id"));
		}
		return tables;
	}

	/** 한 환자가 가진 기록 테이블의 모든 행 */
	private Map<String, List<Map<String, Object>>> snapshotOf(Patient patient) {
		long id = patient.id();
		Map<String, List<Map<String, Object>>> tables = new LinkedHashMap<>();
		tables.put("meal_record", jdbc.queryForList("select * from meal_record where user_id = ? order by id", id));
		tables.put("meal_food", jdbc.queryForList("""
				select * from meal_food where meal_record_id in (select id from meal_record where user_id = ?) order by id
				""", id));
		tables.put("food", jdbc.queryForList("select * from food where user_id = ? order by id", id));
		tables.put("bowel_record", jdbc.queryForList("select * from bowel_record where user_id = ? order by id", id));
		tables.put("weight_record", jdbc.queryForList("select * from weight_record where user_id = ? order by id", id));
		tables.put("sleep_record", jdbc.queryForList("select * from sleep_record where user_id = ? order by id", id));
		tables.put("user_medicine", jdbc.queryForList("select * from user_medicine where user_id = ? order by id", id));
		tables.put("medication_schedule", jdbc.queryForList("""
				select * from medication_schedule where user_medicine_id in (select id from user_medicine where user_id = ?) order by id
				""", id));
		tables.put("medication_log", jdbc.queryForList("""
				select * from medication_log where user_medicine_id in (select id from user_medicine where user_id = ?) order by id
				""", id));
		return tables;
	}

	/** 보호자1이 주인인 기록 수 (식사·음식·배변·체중·수면·내 약) */
	private int guardianOwnedRows() {
		int count = 0;
		for (String table : List.of("meal_record", "food", "bowel_record", "weight_record", "sleep_record", "user_medicine")) {
			count += jdbc.queryForObject("select count(*) from " + table + " where user_id = ?", Integer.class, guardian1);
		}
		return count;
	}

	// ===== ① 5종 × 3단계 × 동작별 =====

	/**
	 * API 24개 × 그 종류의 공개 범위 3단계 = 72개 경우.
	 * 대상 종류가 PRIVATE·VIEW이면 나머지 4종은 EDIT로 열어, 다른 종류가 열려 있어도 새지 않는지 본다.
	 * 대상 종류가 EDIT이면 나머지 4종은 PRIVATE로 두어, 다른 종류에 기대지 않고 동작하는지 본다.
	 */
	static Stream<Arguments> matrixCases() {
		return Arrays.stream(Endpoint.values())
				.flatMap(endpoint -> Arrays.stream(GuardianAccess.values())
						.map(level -> Arguments.of(endpoint, level)));
	}

	@Nested
	@DisplayName("① 모든 API를 5종 × 3단계 × 동작별로")
	class Matrix {

		@ParameterizedTest(name = "{0} · {1}")
		@MethodSource("com.gutlog.domain.guardian.access.GuardianPermissionMatrixTest#matrixCases")
		@DisplayName("허용이면 200이고 다른 환자의 기록은 그대로이며, 거부면 404·G007이고 DB는 그대로다")
		void matrix(Endpoint endpoint, GuardianAccess level) throws Exception {
			GuardianAccess others = level == GuardianAccess.EDIT ? GuardianAccess.PRIVATE : GuardianAccess.EDIT;
			setAccess(patient1, endpoint.kind, level, others);
			var before = snapshot();
			var patient2Before = snapshotOf(patient2);
			var patient3Before = snapshotOf(patient3);

			ResultActions result = call(endpoint, patient1);

			if (endpoint.allowedAt(level)) {
				expectOk(result);
				assertThat(snapshotOf(patient2)).isEqualTo(patient2Before);
				assertThat(snapshotOf(patient3)).isEqualTo(patient3Before);
				assertThat(guardianOwnedRows()).isZero();
			} else {
				expectAccessDenied(result);
				assertThat(snapshot()).isEqualTo(before);
			}
		}
	}

	// ===== ② 남의 기록 id =====

	/** 기록 id를 받는 API 9개 × 방향 3개 = 27개 경우 */
	static Stream<Arguments> idCases() {
		return Arrays.stream(IdEndpoint.values())
				.flatMap(endpoint -> Arrays.stream(Direction.values())
						.map(direction -> Arguments.of(endpoint, direction)));
	}

	@Nested
	@DisplayName("② 경로의 환자와 기록 주인이 다르면")
	class OtherPatientsRecord {

		@BeforeEach
		void openAll() throws Exception {
			setAllAccess(patient1, GuardianAccess.EDIT);
			setAllAccess(patient2, GuardianAccess.EDIT);
			setAllAccess(patient3, GuardianAccess.EDIT);
		}

		@ParameterizedTest(name = "{0} · {1}")
		@MethodSource("com.gutlog.domain.guardian.access.GuardianPermissionMatrixTest#idCases")
		@DisplayName("각 기록 종류의 기존 404이고 DB는 그대로다 (공개 범위는 모두 수정 가능)")
		void otherPatientsId(IdEndpoint endpoint, Direction direction) throws Exception {
			Patient path = switch (direction) {
				case P1_PATH_P2_RECORD, P1_PATH_P3_RECORD -> patient1;
				case P2_PATH_P1_RECORD -> patient2;
			};
			Patient owner = switch (direction) {
				case P1_PATH_P2_RECORD -> patient2;
				case P2_PATH_P1_RECORD -> patient1;
				case P1_PATH_P3_RECORD -> patient3;
			};
			var before = snapshot();

			expectNotFound(perform(endpoint.builder.build(GuardianPermissionMatrixTest.this, path, owner), guardian1Token),
					endpoint.notFoundMessage);

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(value = Kind.class, names = {"WEIGHT", "SLEEP"})
		@DisplayName("체중·수면: 환자1에게만 기록이 없는 날짜를 환자1 경로로 다루면 환자2·환자3의 같은 날짜 기록은 그대로다")
		void dateOnlyOthersHave(Kind kind) throws Exception {
			String own = kind == Kind.WEIGHT ? "/api/record/weight/" : "/api/record/sleep/";
			String guardianPath = patient1.base() + (kind == Kind.WEIGHT ? "/record/weight" : "/record/sleep");
			String notFound = kind == Kind.WEIGHT ? MSG_WEIGHT_NOT_FOUND : MSG_SLEEP_NOT_FOUND;
			String body = kind == Kind.WEIGHT ? weightJson("61.3") : sleepJson("450");
			perform(delete(own + today), patient1.token()).andExpect(status().isOk());
			var patient2Before = snapshotOf(patient2);
			var patient3Before = snapshotOf(patient3);

			// 조회: 환자1에게는 그 날짜 기록이 없다
			perform(get(guardianPath).param("from", today.toString()).param("to", today.toString()), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(0)));
			// 삭제: 환자1의 기록이 없으니 기존 404이고 남의 기록은 지워지지 않는다
			expectNotFound(perform(delete(guardianPath + "/" + today), guardian1Token), notFound);
			// 등록: 환자1의 기록이 새로 생기고 남의 기록은 바뀌지 않는다
			expectOk(perform(put(guardianPath + "/" + today).contentType(MediaType.APPLICATION_JSON).content(body),
					guardian1Token));

			String table = kind == Kind.WEIGHT ? "weight_record" : "sleep_record";
			assertThat(jdbc.queryForObject("select count(*) from " + table + " where user_id = ?", Integer.class, patient1.id()))
					.isOne();
			assertThat(snapshotOf(patient2)).isEqualTo(patient2Before);
			assertThat(snapshotOf(patient3)).isEqualTo(patient3Before);
		}
	}

	// ===== ③ 해제·축소 직후 =====

	@Nested
	@DisplayName("③ 해제·축소 직후 (토큰은 그대로)")
	class RightAfterChange {

		/** 환자1·환자2를 모두 수정 가능으로 열고, 바꾸기 직전에 환자1 경로로 한 번 부르면 200인 것을 확인한다 */
		@BeforeEach
		void openAll() throws Exception {
			setAllAccess(patient1, GuardianAccess.EDIT);
			setAllAccess(patient2, GuardianAccess.EDIT);
		}

		private void expectAllowedOnce(Endpoint endpoint) throws Exception {
			expectOk(call(endpoint, patient1));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("환자가 해제하면 다음 요청부터 404·G007이고 DB는 그대로이며, 보호자의 환자2 경로는 그대로 된다")
		void patientDisconnects(Endpoint endpoint) throws Exception {
			expectAllowedOnce(endpoint);

			perform(delete("/api/my-guardian"), patient1.token()).andExpect(status().isOk());
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1));
			assertThat(snapshot()).isEqualTo(before);
			expectOk(call(endpoint, patient2));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("보호자가 해제하면 다음 요청부터 404·G007이고 DB는 그대로이며, 환자2 경로는 그대로 된다")
		void guardianDisconnects(Endpoint endpoint) throws Exception {
			expectAllowedOnce(endpoint);

			perform(delete("/api/guardian/patients/" + patient1.id()), guardian1Token).andExpect(status().isOk());
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1));
			assertThat(snapshot()).isEqualTo(before);
			expectOk(call(endpoint, patient2));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("그 종류를 수정 가능에서 보기만으로 줄이면 다음 요청부터 쓰기는 404·G007, 조회는 200이다")
		void shrinkToView(Endpoint endpoint) throws Exception {
			expectAllowedOnce(endpoint);

			setAccess(patient1, endpoint.kind, GuardianAccess.VIEW, GuardianAccess.EDIT);
			var before = snapshot();

			ResultActions result = call(endpoint, patient1);

			if (endpoint.needsEdit) {
				expectAccessDenied(result);
			} else {
				expectOk(result);
			}
			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("그 종류를 수정 가능에서 비공개로 줄이면 다음 요청부터 404·G007이고 DB는 그대로다")
		void shrinkToPrivate(Endpoint endpoint) throws Exception {
			expectAllowedOnce(endpoint);

			setAccess(patient1, endpoint.kind, GuardianAccess.PRIVATE, GuardianAccess.EDIT);
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1));
			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("해제 뒤 다시 연결하면 공개 범위가 전부 비공개로 돌아가 404·G007이다 (Q8)")
		void relinkResetsAccess(Endpoint endpoint) throws Exception {
			expectAllowedOnce(endpoint);

			perform(delete("/api/my-guardian"), patient1.token()).andExpect(status().isOk());
			link(patient1.token(), guardian1Token);
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1));
			assertThat(snapshot()).isEqualTo(before);
		}
	}
}
