package com.gutlog.domain.guardian.controller;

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
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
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
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 보호자의 자기 기록 API 차단 통합 테스트 (G09, design.md 4.3, 5.3, Q9, Q10).
 *
 * - 자기 기록 API 24개(식사 6, 배변 5, 체중 3, 수면 3, 복약 3, 내 약 4)를 모두 부른다.
 * - "기록이 있는 보호자 계정"(Q10, G09 전에 보호자가 만든 기록)은 환자로 가입해 API로 기록을 만든 뒤
 *   DB에서 역할을 GUARDIAN으로 바꿔서 만든다. 역할은 토큰에 없으므로 그 전에 받은 토큰을 그대로 쓴다.
 * - 막혔는지는 응답(404, G007 문구)과 DB 전체 스냅숏(기록 테이블과 users의 모든 행)이 그대로인지로 확인한다.
 * - 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 * - "오늘"은 서버의 Clock 기준이다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GuardianOwnRecordBlockTest {

	private static final String MSG_ACCESS_NOT_FOUND = "기록을 찾을 수 없습니다.";

	/** 스냅숏을 뜨는 테이블. 기록 테이블 전부와 users */
	private static final List<String> TABLES = List.of(
			"users", "meal_record", "food", "meal_food", "bowel_record", "weight_record", "sleep_record",
			"user_medicine", "medication_schedule", "medication_log");

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;
	@Autowired Clock clock;

	@Autowired UserRepository userRepository;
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

	private String token;
	private Fixture fixture;

	/** 요청에 넣을 값. 모두 이 사용자의 기록이다 */
	record Fixture(LocalDate today, long mealId, long bowelId, long userMedicineId, long otherMedicineId) {}

	/**
	 * 자기 기록 API 24개. writes는 정상 사용자가 불렀을 때 DB가 바뀌는 요청인지다.
	 * 기록 시각은 하루의 시작(00:00)으로 둬서 테스트를 언제 돌려도 미래 시각이 되지 않게 한다.
	 */
	enum Endpoint {
		MEAL_CREATE("식사 등록", HttpMethod.POST, true,
				f -> "/api/record/meal",
				f -> "{\"eatenAt\": \"%sT00:00:00\", \"foods\": [\"죽\"]}".formatted(f.today())),
		MEAL_GET("식사 단건 조회", HttpMethod.GET, false,
				f -> "/api/record/meal/" + f.mealId(), f -> null),
		MEAL_LIST("식사 기간 조회", HttpMethod.GET, false,
				f -> "/api/record/meal?from=%s&to=%s".formatted(f.today(), f.today()), f -> null),
		MEAL_UPDATE("식사 수정", HttpMethod.PUT, true,
				f -> "/api/record/meal/" + f.mealId(),
				f -> "{\"eatenAt\": \"%sT00:00:00\", \"foods\": [\"죽\", \"사과\"]}".formatted(f.today())),
		MEAL_DELETE("식사 삭제", HttpMethod.DELETE, true,
				f -> "/api/record/meal/" + f.mealId(), f -> null),
		MEAL_FOODS("내 음식 목록", HttpMethod.GET, false,
				f -> "/api/record/meal/foods", f -> null),

		BOWEL_CREATE("배변 등록", HttpMethod.POST, true,
				f -> "/api/record/bowel",
				f -> "{\"bowelAt\": \"%sT00:00:00\", \"bleeding\": false, \"bowelCondition\": \"TYPE_4\", \"painLevel\": 1, \"memo\": null}"
						.formatted(f.today())),
		BOWEL_GET("배변 단건 조회", HttpMethod.GET, false,
				f -> "/api/record/bowel/" + f.bowelId(), f -> null),
		BOWEL_LIST("배변 기간 조회", HttpMethod.GET, false,
				f -> "/api/record/bowel?from=%s&to=%s".formatted(f.today(), f.today()), f -> null),
		BOWEL_UPDATE("배변 수정", HttpMethod.PUT, true,
				f -> "/api/record/bowel/" + f.bowelId(),
				f -> "{\"bowelAt\": \"%sT00:00:00\", \"bleeding\": true, \"bowelCondition\": \"TYPE_6\", \"painLevel\": 5, \"memo\": \"수정\"}"
						.formatted(f.today())),
		BOWEL_DELETE("배변 삭제", HttpMethod.DELETE, true,
				f -> "/api/record/bowel/" + f.bowelId(), f -> null),

		WEIGHT_LIST("체중 기간 조회", HttpMethod.GET, false,
				f -> "/api/record/weight?from=%s&to=%s".formatted(f.today(), f.today()), f -> null),
		WEIGHT_SAVE("체중 덮어쓰기", HttpMethod.PUT, true,
				f -> "/api/record/weight/" + f.today(), f -> "{\"weight\": 61.5}"),
		WEIGHT_DELETE("체중 삭제", HttpMethod.DELETE, true,
				f -> "/api/record/weight/" + f.today(), f -> null),

		SLEEP_LIST("수면 기간 조회", HttpMethod.GET, false,
				f -> "/api/record/sleep?from=%s&to=%s".formatted(f.today(), f.today()), f -> null),
		SLEEP_SAVE("수면 덮어쓰기", HttpMethod.PUT, true,
				f -> "/api/record/sleep/" + f.today(), f -> "{\"sleepMinutes\": 480}"),
		SLEEP_DELETE("수면 삭제", HttpMethod.DELETE, true,
				f -> "/api/record/sleep/" + f.today(), f -> null),

		MEDICATION_DAILY("복약 일별 조회", HttpMethod.GET, false,
				f -> "/api/record/medication/daily?date=" + f.today(), f -> null),
		MEDICATION_LIST("복약 기간 조회", HttpMethod.GET, false,
				f -> "/api/record/medication?from=%s&to=%s".formatted(f.today(), f.today()), f -> null),
		MEDICATION_TOGGLE("복용 체크", HttpMethod.POST, true,
				f -> "/api/record/medication/%d/%s/1/toggle".formatted(f.userMedicineId(), f.today()), f -> null),

		MY_MEDICINES_LIST("내 약 목록", HttpMethod.GET, false,
				f -> "/api/my-medicines", f -> null),
		MY_MEDICINES_CREATE("내 약 등록", HttpMethod.POST, true,
				f -> "/api/my-medicines",
				f -> "{\"medicineId\": %d, \"scheduleType\": \"DAILY\", \"dailyDoseCount\": 1, \"doseAmount\": 1}"
						.formatted(f.otherMedicineId())),
		MY_MEDICINES_UPDATE("내 약 수정", HttpMethod.PUT, true,
				f -> "/api/my-medicines/" + f.userMedicineId(),
				f -> "{\"scheduleType\": \"DAILY\", \"dailyDoseCount\": 2, \"doseAmount\": 1, \"doseMemo\": \"식전\"}"),
		MY_MEDICINES_DELETE("내 약 중단", HttpMethod.DELETE, true,
				f -> "/api/my-medicines/" + f.userMedicineId(), f -> null);

		final String label;
		final HttpMethod method;
		final boolean writes;
		final Function<Fixture, String> path;
		final Function<Fixture, String> body;

		Endpoint(String label, HttpMethod method, boolean writes, Function<Fixture, String> path, Function<Fixture, String> body) {
			this.label = label;
			this.method = method;
			this.writes = writes;
			this.path = path;
			this.body = body;
		}

		MockHttpServletRequestBuilder build(Fixture f) {
			MockHttpServletRequestBuilder builder = request(method, path.apply(f));
			String content = body.apply(f);
			if (content != null) {
				builder.contentType(MediaType.APPLICATION_JSON).content(content);
			}
			return builder;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	@BeforeEach
	void setUp() throws Exception {
		LocalDate today = LocalDate.now(clock);
		token = signupAndLogin("ownrecord", "기록주인");

		long mealId = idOf(perform(post("/api/record/meal").contentType(MediaType.APPLICATION_JSON).content("""
				{"eatenAt": "%sT00:00:00", "foods": ["밥", "미역국"]}
				""".formatted(today))));
		long bowelId = idOf(perform(post("/api/record/bowel").contentType(MediaType.APPLICATION_JSON).content("""
				{"bowelAt": "%sT00:00:00", "bleeding": false, "bowelCondition": "TYPE_4", "painLevel": 2, "memo": "기존"}
				""".formatted(today))));
		perform(request(HttpMethod.PUT, "/api/record/weight/" + today).contentType(MediaType.APPLICATION_JSON)
				.content("{\"weight\": 60.0}")).andExpect(status().isOk());
		perform(request(HttpMethod.PUT, "/api/record/sleep/" + today).contentType(MediaType.APPLICATION_JSON)
				.content("{\"sleepMinutes\": 420}")).andExpect(status().isOk());
		long pentasaTabletId = medicineId("펜타사");
		long userMedicineId = idOf(perform(post("/api/my-medicines").contentType(MediaType.APPLICATION_JSON).content("""
				{"medicineId": %d, "scheduleType": "DAILY", "dailyDoseCount": 3, "doseAmount": 1.5, "doseMemo": "식후"}
				""".formatted(pentasaTabletId))));
		perform(post("/api/record/medication/%d/%s/1/toggle".formatted(userMedicineId, today)))
				.andExpect(status().isOk());

		fixture = new Fixture(today, mealId, bowelId, userMedicineId, medicineId("아사콜"));
	}

	@AfterEach
	void cleanUp() {
		medicationLogRepository.deleteAllInBatch();
		medicationScheduleRepository.deleteAllInBatch();
		userMedicineRepository.deleteAllInBatch();
		mealFoodRepository.deleteAllInBatch();
		foodRepository.deleteAllInBatch();
		mealRecordRepository.deleteAllInBatch();
		bowelRecordRepository.deleteAllInBatch();
		weightRecordRepository.deleteAllInBatch();
		sleepRecordRepository.deleteAllInBatch();
		userRepository.deleteAllInBatch();
	}

	// ===== 준비 도우미 =====

	private String signupAndLogin(String username, String nickname) throws Exception {
		mockMvc.perform(post("/api/users/signup").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123", "nickname": "%s", "role": "PATIENT", "ibdType": "CROHNS_DISEASE"}
						""".formatted(username, nickname)))
				.andExpect(status().isOk());
		return login(username);
	}

	private String login(String username) throws Exception {
		String body = mockMvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123"}
						""".formatted(username)))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return "Bearer " + JsonPath.read(body, "$.data.accessToken");
	}

	private long medicineId(String brandName) {
		return medicineRepository.findByGenericNameAndBrandNameAndDosageForm("메살라진", brandName, DosageForm.TABLET)
				.orElseThrow().getId();
	}

	private static long idOf(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	/** 역할만 바꾼다. 환자가 아니면 ibdType을 비운다. 토큰은 다시 받지 않는다 */
	private void changeRole(Role role) {
		if (role == Role.PATIENT) {
			jdbc.update("update users set role = 'PATIENT' where username = 'ownrecord'");
		} else {
			jdbc.update("update users set role = ?, ibd_type = null where username = 'ownrecord'", role.name());
		}
	}

	private ResultActions perform(MockHttpServletRequestBuilder builder) throws Exception {
		return perform(builder, token);
	}

	private ResultActions perform(MockHttpServletRequestBuilder builder, String bearer) throws Exception {
		return mockMvc.perform(builder.header("Authorization", bearer));
	}

	private Map<String, List<Map<String, Object>>> snapshot() {
		Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
		for (String table : TABLES) {
			result.put(table, jdbc.queryForList("select * from " + table + " order by id"));
		}
		return result;
	}

	private long countOf(String table) {
		Long userId = userRepository.findByUsername("ownrecord").orElseThrow().getId();
		String sql = switch (table) {
			case "medication_schedule", "medication_log" ->
					"select count(*) from " + table + " t join user_medicine um on t.user_medicine_id = um.id where um.user_id = ?";
			default -> "select count(*) from " + table + " where user_id = ?";
		};
		return jdbc.queryForObject(sql, Long.class, userId);
	}

	private static void expectBlocked(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.data").value(nullValue()))
				.andExpect(jsonPath("$.message").value(MSG_ACCESS_NOT_FOUND));
	}

	static Stream<Arguments> notGuardianRolesAndEndpoints() {
		List<Arguments> arguments = new ArrayList<>();
		for (Role role : List.of(Role.PATIENT, Role.OTHER)) {
			Arrays.stream(Endpoint.values()).forEach(e -> arguments.add(Arguments.of(role, e)));
		}
		return arguments.stream();
	}

	// ===== 보호자 =====

	@Nested
	@DisplayName("보호자가 자기 기록 API를 부르면")
	class Guardian {

		@BeforeEach
		void becomeGuardian() {
			changeRole(Role.GUARDIAN);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("404와 G007 문구가 오고, DB는 그대로다")
		void blocked(Endpoint endpoint) throws Exception {
			var before = snapshot();

			expectBlocked(perform(endpoint.build(fixture)));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("요청 형식이 틀려도 400이 아니라 404다 (검증보다 먼저 막는다)")
		void blockedBeforeValidation() throws Exception {
			var before = snapshot();
			LocalDate today = fixture.today();

			expectBlocked(perform(post("/api/record/meal").contentType(MediaType.APPLICATION_JSON).content("{}")));
			expectBlocked(perform(post("/api/record/bowel").contentType(MediaType.APPLICATION_JSON).content("{")));
			expectBlocked(perform(get("/api/record/meal").param("from", today.toString())
					.param("to", today.minusDays(1).toString())));
			expectBlocked(perform(get("/api/record/weight")));
			expectBlocked(perform(get("/api/record/meal/abc")));
			expectBlocked(perform(request(HttpMethod.PUT, "/api/record/sleep/" + today)
					.contentType(MediaType.APPLICATION_JSON).content("{\"sleepMinutes\": 45}")));
			expectBlocked(perform(post("/api/my-medicines").contentType(MediaType.APPLICATION_JSON).content("{}")));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("없는 기록 id도 종류별 문구가 아니라 같은 404 문구다")
		void missingIdSameMessage() throws Exception {
			expectBlocked(perform(get("/api/record/meal/" + Long.MAX_VALUE)));
			expectBlocked(perform(get("/api/record/bowel/" + Long.MAX_VALUE)));
			expectBlocked(perform(request(HttpMethod.PUT, "/api/my-medicines/" + Long.MAX_VALUE)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"scheduleType\": \"DAILY\", \"dailyDoseCount\": 1, \"doseAmount\": 1}")));
		}

		@Test
		@DisplayName("Q10: 보호자 계정에 남은 기존 기록은 지우거나 바꾸지 않는다")
		void existingRecordsKept() throws Exception {
			var before = snapshot();

			for (Endpoint endpoint : Endpoint.values()) {
				expectBlocked(perform(endpoint.build(fixture)));
			}

			assertThat(snapshot()).isEqualTo(before);
			assertThat(countOf("meal_record")).isEqualTo(1);
			assertThat(countOf("food")).isEqualTo(2);
			assertThat(countOf("bowel_record")).isEqualTo(1);
			assertThat(countOf("weight_record")).isEqualTo(1);
			assertThat(countOf("sleep_record")).isEqualTo(1);
			assertThat(countOf("user_medicine")).isEqualTo(1);
			assertThat(countOf("medication_schedule")).isEqualTo(1);
			assertThat(countOf("medication_log")).isEqualTo(1);
		}

		@Test
		@DisplayName("자기 기록 API가 아닌 API는 그대로 쓸 수 있다 (내 정보, 약 검색, 연결 목록)")
		void otherApisAllowed() throws Exception {
			perform(get("/api/users/me")).andExpect(status().isOk())
					.andExpect(jsonPath("$.data.role").value("GUARDIAN"));
			perform(get("/api/medicines").param("keyword", "펜타사")).andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true));
			perform(get("/api/guardian/patients")).andExpect(status().isOk())
					.andExpect(jsonPath("$.data").isArray());
		}

		@Test
		@DisplayName("ADMIN 권한인 보호자도 자기 기록 API는 막히고, 관리자 API는 그대로 쓴다")
		void adminGuardian() throws Exception {
			jdbc.update("update users set authority = 'ADMIN' where username = 'ownrecord'");
			String adminToken = login("ownrecord");   // 권한은 토큰에 들어가므로 다시 받는다

			expectBlocked(perform(get("/api/record/meal").param("from", fixture.today().toString())
					.param("to", fixture.today().toString()), adminToken));
			expectBlocked(perform(get("/api/my-medicines"), adminToken));
			perform(get("/api/admin/medicines"), adminToken).andExpect(status().isOk());
		}

		@Test
		@DisplayName("토큰 없이 부르면 기존처럼 401이다")
		void noTokenStill401() throws Exception {
			mockMvc.perform(get("/api/record/meal/foods")).andExpect(status().isUnauthorized());
			mockMvc.perform(get("/api/my-medicines")).andExpect(status().isUnauthorized());
		}
	}

	// ===== 환자·기타 =====

	@Nested
	@DisplayName("환자·기타가 자기 기록 API를 부르면")
	class NotGuardian {

		@ParameterizedTest(name = "{0} · {1}")
		@MethodSource("com.gutlog.domain.guardian.controller.GuardianOwnRecordBlockTest#notGuardianRolesAndEndpoints")
		@DisplayName("기존처럼 200이고, 저장·삭제 요청만 DB를 바꾼다")
		void allowed(Role role, Endpoint endpoint) throws Exception {
			changeRole(role);
			var before = snapshot();

			perform(endpoint.build(fixture)).andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true));

			if (endpoint.writes) {
				assertThat(snapshot()).isNotEqualTo(before);
			} else {
				assertThat(snapshot()).isEqualTo(before);
			}
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(value = Role.class, names = {"PATIENT", "OTHER"})
		@DisplayName("없는 기록 id는 기존처럼 종류별 404 문구다")
		void missingIdKeepsOwnMessage(Role role) throws Exception {
			changeRole(role);

			perform(get("/api/record/meal/" + Long.MAX_VALUE)).andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value("식사 기록을 찾을 수 없습니다."));
			perform(get("/api/record/bowel/" + Long.MAX_VALUE)).andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value("배변 기록을 찾을 수 없습니다."));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(value = Role.class, names = {"PATIENT", "OTHER"})
		@DisplayName("요청 형식이 틀리면 기존처럼 400이다")
		void validationStill400(Role role) throws Exception {
			changeRole(role);

			perform(post("/api/record/meal").contentType(MediaType.APPLICATION_JSON).content("{}"))
					.andExpect(status().isBadRequest());
			perform(get("/api/record/weight")).andExpect(status().isBadRequest());
		}
	}
}
