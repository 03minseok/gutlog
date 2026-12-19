package com.gutlog.domain.guardian.meal.controller;

import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;
import com.gutlog.domain.guardian.link.repository.GuardianCodeAttemptRepository;
import com.gutlog.domain.guardian.link.repository.GuardianInviteCodeRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkHistoryRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.guardian.link.repository.GuardianShareConsentRepository;
import com.gutlog.domain.record.meal.repository.FoodRepository;
import com.gutlog.domain.record.meal.repository.MealFoodRepository;
import com.gutlog.domain.record.meal.repository.MealRecordRepository;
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
import static org.hamcrest.Matchers.containsInAnyOrder;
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
 * 보호자의 환자 식사 기록 API 통합 테스트 (G10, design.md 3.3, 4.3, 4.4, Q9, Q12, Q13).
 *
 * - 연결·공개 범위 변경·해제는 이미 구현된 실제 API로 한다.
 * - 환자1은 보호자1과 연결되어 있다. 보호자1은 환자2와도 연결되어 있어서(보호자당 2명),
 *   환자1의 경로에 환자2의 식사 id를 넣는 경우를 확인할 수 있다. 보호자2는 아무와도 연결되지 않았다.
 * - 막혔는지는 응답(404, G007 문구, data null)과 식사 관련 테이블 스냅숏이 그대로인지로 확인한다.
 * - 요청 형식 오류는 권한 검사보다 먼저 400이 난다. (G10 결정: A안)
 * - 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 * - 식사 시각은 오늘 00:00 기준으로 둬서 테스트를 언제 돌려도 미래 시각이 되지 않게 한다. "오늘"은 서버의 Clock 기준이다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GuardianMealTest {

	private static final String MSG_ACCESS_NOT_FOUND = "기록을 찾을 수 없습니다.";
	private static final String MSG_MEAL_NOT_FOUND = "식사 기록을 찾을 수 없습니다.";
	private static final String MSG_BAD_REQUEST = "잘못된 요청입니다.";
	private static final String MSG_INVALID_DATE_RANGE = "날짜 범위가 올바르지 않습니다.";

	/** 스냅숏을 뜨는 테이블 */
	private static final List<String> MEAL_TABLES = List.of("meal_record", "food", "meal_food");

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

	private LocalDate today;

	private String patient1Token;
	private String patient2Token;
	private String guardian1Token;
	private String guardian2Token;
	private String otherToken;

	private long patient1;
	private long patient2;
	private long guardian1;

	/** 환자1이 직접 쓴 식사 (밥, 미역국) */
	private long patient1MealId;
	/** 환자2가 직접 쓴 식사 (빵) */
	private long patient2MealId;

	/** 보호자의 식사 API 6개. write는 EDIT가 있어야 하는 요청인지다 (음식 목록은 Q12로 EDIT) */
	enum Endpoint {
		LIST("기간 조회", false, (t, path) -> get(path).param("from", t.today.toString()).param("to", t.today.toString())),
		GET("단건 조회", false, (t, path) -> get(path + "/" + t.patient1MealId)),
		CREATE("등록", true, (t, path) -> post(path).contentType(MediaType.APPLICATION_JSON)
				.content(mealJson(t.today, "죽"))),
		UPDATE("수정", true, (t, path) -> put(path + "/" + t.patient1MealId).contentType(MediaType.APPLICATION_JSON)
				.content(mealJson(t.today, "죽", "사과"))),
		DELETE("삭제", true, (t, path) -> delete(path + "/" + t.patient1MealId)),
		FOODS("음식 목록", true, (t, path) -> get(path + "/foods"));

		final String label;
		final boolean write;
		final BiFunction<GuardianMealTest, String, MockHttpServletRequestBuilder> builder;

		Endpoint(String label, boolean write, BiFunction<GuardianMealTest, String, MockHttpServletRequestBuilder> builder) {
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

		patient1MealId = idOf(perform(post("/api/record/meal").contentType(MediaType.APPLICATION_JSON)
				.content(mealJson(today, "밥", "미역국")), patient1Token));
		patient2MealId = idOf(perform(post("/api/record/meal").contentType(MediaType.APPLICATION_JSON)
				.content(mealJson(today, "빵")), patient2Token));
	}

	@AfterEach
	void cleanUp() {
		mealFoodRepository.deleteAllInBatch();
		foodRepository.deleteAllInBatch();
		mealRecordRepository.deleteAllInBatch();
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

	/** 환자가 식사 공개 범위만 바꾼다. 나머지 종류는 비공개다 */
	private void setMealAccess(String patientToken, String level) throws Exception {
		perform(put("/api/my-guardian/access").contentType(MediaType.APPLICATION_JSON).content("""
				{"meal": "%s", "bowel": "PRIVATE", "medication": "PRIVATE", "weight": "PRIVATE", "sleep": "PRIVATE"}
				""".formatted(level)), patientToken)
				.andExpect(status().isOk());
	}

	private long id(String username) {
		return userRepository.findByUsername(username).orElseThrow().getId();
	}

	private static String mealJson(LocalDate date, String... foods) {
		StringBuilder list = new StringBuilder();
		for (String food : foods) {
			if (!list.isEmpty()) {
				list.append(", ");
			}
			list.append('"').append(food).append('"');
		}
		return "{\"eatenAt\": \"%sT00:00:00\", \"foods\": [%s]}".formatted(date, list);
	}

	private static String mealPath(long patientId) {
		return "/api/guardian/patients/" + patientId + "/record/meal";
	}

	private ResultActions perform(MockHttpServletRequestBuilder builder, String token) throws Exception {
		return mockMvc.perform(builder.header("Authorization", token));
	}

	private ResultActions call(Endpoint endpoint, long patientId, String token) throws Exception {
		return perform(endpoint.builder.apply(this, mealPath(patientId)), token);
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

	private static void expectMealNotFound(ResultActions result) throws Exception {
		result.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value(MSG_MEAL_NOT_FOUND));
	}

	/** 식사 관련 테이블의 모든 행 */
	private Map<String, List<Map<String, Object>>> snapshot() {
		return MEAL_TABLES.stream().collect(java.util.stream.Collectors.toMap(
				table -> table, table -> jdbc.queryForList("select * from " + table + " order by id")));
	}

	private Long lastWrittenBy(long mealId) {
		return jdbc.queryForObject("select last_written_by_id from meal_record where id = ?", Long.class, mealId);
	}

	private Long ownerOf(long mealId) {
		return jdbc.queryForObject("select user_id from meal_record where id = ?", Long.class, mealId);
	}

	private int foodCount(long userId) {
		return jdbc.queryForObject("select count(*) from food where user_id = ?", Integer.class, userId);
	}

	/** 환자 본인 API로 본 식사 */
	private ResultActions patientGet(long mealId, String patientToken) throws Exception {
		return perform(get("/api/record/meal/" + mealId), patientToken);
	}

	// ===== 공개 범위별 =====

	@Nested
	@DisplayName("공개 범위별로")
	class ByAccess {

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("비공개면 6개 API 모두 404·G007이고 DB는 그대로다")
		void privateDeniesAll(Endpoint endpoint) throws Exception {
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1, guardian1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("보기만이면 조회 2개만 200이고, 등록·수정·삭제·음식 목록은 404·G007이며 DB는 그대로다")
		void viewAllowsReadOnly(Endpoint endpoint) throws Exception {
			setMealAccess(patient1Token, "VIEW");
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
		@DisplayName("수정 가능이면 6개 API 모두 200이다")
		void editAllowsAll(Endpoint endpoint) throws Exception {
			setMealAccess(patient1Token, "EDIT");

			call(endpoint, patient1, guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true));
		}

		@Test
		@DisplayName("다른 종류를 수정 가능으로 열어도 식사가 비공개면 막힌다")
		void otherKindsDoNotOpenMeal() throws Exception {
			perform(put("/api/my-guardian/access").contentType(MediaType.APPLICATION_JSON).content("""
					{"meal": "PRIVATE", "bowel": "EDIT", "medication": "EDIT", "weight": "EDIT", "sleep": "EDIT"}
					"""), patient1Token).andExpect(status().isOk());

			for (Endpoint endpoint : Endpoint.values()) {
				expectAccessDenied(call(endpoint, patient1, guardian1Token));
			}
		}
	}

	// ===== 조회 =====

	@Nested
	@DisplayName("조회 (보기만)")
	class Read {

		@BeforeEach
		void view() throws Exception {
			setMealAccess(patient1Token, "VIEW");
		}

		@Test
		@DisplayName("기간 조회는 환자의 식사만 환자 API와 같은 모양으로 준다")
		void listSameAsPatient() throws Exception {
			String guardianBody = perform(get(mealPath(patient1)).param("from", today.toString()).param("to", today.toString()),
					guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(patient1MealId))
					.andExpect(jsonPath("$.data[0].eatenAt").value(today + "T00:00:00"))
					.andExpect(jsonPath("$.data[0].foods", containsInAnyOrder("밥", "미역국")))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(false))
					.andReturn().getResponse().getContentAsString();
			String patientBody = perform(get("/api/record/meal").param("from", today.toString()).param("to", today.toString()),
					patient1Token)
					.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

			assertThat(guardianBody).isEqualTo(patientBody);
		}

		@Test
		@DisplayName("기간 밖의 식사는 빠진다")
		void outsideRange() throws Exception {
			perform(get(mealPath(patient1)).param("from", today.minusDays(3).toString())
					.param("to", today.minusDays(1).toString()), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(0)));
		}

		@Test
		@DisplayName("단건 조회는 음식 이름과 작성자 표시를 함께 준다")
		void single() throws Exception {
			perform(get(mealPath(patient1) + "/" + patient1MealId), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.id").value(patient1MealId))
					.andExpect(jsonPath("$.data.foods", containsInAnyOrder("밥", "미역국")))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("from이 to보다 늦으면 기존처럼 400·날짜 범위 문구다")
		void invalidRange() throws Exception {
			perform(get(mealPath(patient1)).param("from", today.toString())
					.param("to", today.minusDays(1).toString()), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_INVALID_DATE_RANGE));
		}

		@Test
		@DisplayName("없는 식사 id는 기존 식사 404 문구다")
		void missingMeal() throws Exception {
			expectMealNotFound(perform(get(mealPath(patient1) + "/" + Long.MAX_VALUE), guardian1Token));
		}

		@Test
		@DisplayName("환자1 경로에 환자2의 식사 id를 넣으면 기존 식사 404다 (보호자가 환자2에게 수정 가능이어도)")
		void otherPatientsMeal() throws Exception {
			setMealAccess(patient2Token, "EDIT");

			expectMealNotFound(perform(get(mealPath(patient1) + "/" + patient2MealId), guardian1Token));
		}

		@Test
		@DisplayName("환자2 경로에서는 환자2의 식사만 보인다")
		void eachPatientOwnPath() throws Exception {
			setMealAccess(patient2Token, "VIEW");

			perform(get(mealPath(patient2)).param("from", today.toString()).param("to", today.toString()), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].id").value(patient2MealId));
		}
	}

	// ===== 등록·수정·삭제 =====

	@Nested
	@DisplayName("등록·수정·삭제 (수정 가능)")
	class Write {

		@BeforeEach
		void edit() throws Exception {
			setMealAccess(patient1Token, "EDIT");
		}

		@Test
		@DisplayName("등록하면 환자의 식사로 저장되고, 작성자는 보호자이며 writtenByGuardian이 true다")
		void create() throws Exception {
			long mealId = idOf(perform(post(mealPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, " 죽 ", "죽", "사과")), guardian1Token)
					.andExpect(jsonPath("$.data.eatenAt").value(today + "T00:00:00"))
					.andExpect(jsonPath("$.data.foods", contains("죽", "사과")))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true)));

			assertThat(ownerOf(mealId)).isEqualTo(patient1);
			assertThat(lastWrittenBy(mealId)).isEqualTo(guardian1);
			patientGet(mealId, patient1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.foods", containsInAnyOrder("죽", "사과")))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("보호자는 자기 식사가 생기지 않는다")
		void noGuardianMeal() throws Exception {
			perform(post(mealPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽")), guardian1Token).andExpect(status().isOk());

			assertThat(jdbc.queryForObject("select count(*) from meal_record where user_id = ?", Integer.class, guardian1))
					.isZero();
		}

		@Test
		@DisplayName("환자가 쓴 식사를 수정하면 전체 교체되고, 작성자가 보호자로 바뀐다")
		void editPatientMeal() throws Exception {
			assertThat(lastWrittenBy(patient1MealId)).isEqualTo(patient1);

			perform(put(mealPath(patient1) + "/" + patient1MealId).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today.minusDays(1), "죽")), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.id").value(patient1MealId))
					.andExpect(jsonPath("$.data.eatenAt").value(today.minusDays(1) + "T00:00:00"))
					.andExpect(jsonPath("$.data.foods", contains("죽")))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));

			assertThat(ownerOf(patient1MealId)).isEqualTo(patient1);
			assertThat(lastWrittenBy(patient1MealId)).isEqualTo(guardian1);
			patientGet(patient1MealId, patient1Token)
					.andExpect(jsonPath("$.data.foods", contains("죽")))
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("보호자가 쓴 식사를 환자가 고치면 writtenByGuardian이 false가 된다 (Q13)")
		void patientEditClearsMark() throws Exception {
			long mealId = idOf(perform(post(mealPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽")), guardian1Token));

			perform(put("/api/record/meal/" + mealId).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽", "김치")), patient1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(lastWrittenBy(mealId)).isEqualTo(patient1);
			perform(get(mealPath(patient1) + "/" + mealId), guardian1Token)
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("환자가 고친 식사를 보호자가 다시 고치면 다시 true가 된다 (Q13)")
		void guardianEditAgain() throws Exception {
			perform(put(mealPath(patient1) + "/" + patient1MealId).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽")), guardian1Token).andExpect(status().isOk());
			perform(put("/api/record/meal/" + patient1MealId).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "밥")), patient1Token).andExpect(status().isOk());

			perform(put(mealPath(patient1) + "/" + patient1MealId).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "국수")), guardian1Token)
					.andExpect(jsonPath("$.data.writtenByGuardian").value(true));
			assertThat(lastWrittenBy(patient1MealId)).isEqualTo(guardian1);
		}

		@Test
		@DisplayName("연결을 해제해도 보호자 작성 표시는 남는다 (4.4, Q14)")
		void markStaysAfterDisconnect() throws Exception {
			long mealId = idOf(perform(post(mealPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽")), guardian1Token));

			perform(delete("/api/my-guardian"), patient1Token).andExpect(status().isOk());

			assertThat(lastWrittenBy(mealId)).isEqualTo(guardian1);
			patientGet(mealId, patient1Token).andExpect(jsonPath("$.data.writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("삭제하면 식사와 음식 연결이 지워지고, 환자의 음식 목록은 남는다")
		void deleteMeal() throws Exception {
			perform(delete(mealPath(patient1) + "/" + patient1MealId), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data").value(nullValue()));

			assertThat(mealRecordRepository.findById(patient1MealId)).isEmpty();
			assertThat(jdbc.queryForObject("select count(*) from meal_food where meal_record_id = ?", Integer.class,
					patient1MealId)).isZero();
			perform(get("/api/record/meal/foods"), patient1Token)
					.andExpect(jsonPath("$.data[*].name", containsInAnyOrder("밥", "미역국")));
			expectMealNotFound(patientGet(patient1MealId, patient1Token));
		}

		@Test
		@DisplayName("없는 식사 id를 수정·삭제하면 기존 식사 404이고 DB는 그대로다")
		void missingMeal() throws Exception {
			var before = snapshot();

			expectMealNotFound(perform(put(mealPath(patient1) + "/" + Long.MAX_VALUE).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽")), guardian1Token));
			expectMealNotFound(perform(delete(mealPath(patient1) + "/" + Long.MAX_VALUE), guardian1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("환자1 경로로 환자2의 식사를 수정·삭제하면 기존 식사 404이고 DB는 그대로다")
		void otherPatientsMeal() throws Exception {
			setMealAccess(patient2Token, "EDIT");
			var before = snapshot();

			expectMealNotFound(perform(put(mealPath(patient1) + "/" + patient2MealId).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽")), guardian1Token));
			expectMealNotFound(perform(delete(mealPath(patient1) + "/" + patient2MealId), guardian1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("환자2 경로로 등록하면 환자2의 식사가 된다")
		void createForOtherPatient() throws Exception {
			setMealAccess(patient2Token, "EDIT");

			long mealId = idOf(perform(post(mealPath(patient2)).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽")), guardian1Token));

			assertThat(ownerOf(mealId)).isEqualTo(patient2);
			assertThat(lastWrittenBy(mealId)).isEqualTo(guardian1);
		}
	}

	// ===== 음식 목록 (Q12) =====

	@Nested
	@DisplayName("음식 목록 (Q12)")
	class Foods {

		@BeforeEach
		void edit() throws Exception {
			setMealAccess(patient1Token, "EDIT");
		}

		@Test
		@DisplayName("보호자가 받는 음식 목록은 환자 본인의 음식 목록과 같다 (많이 먹은 순)")
		void sameAsPatient() throws Exception {
			perform(post("/api/record/meal").contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "미역국")), patient1Token).andExpect(status().isOk());

			String guardianBody = perform(get(mealPath(patient1) + "/foods"), guardian1Token)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data[*].name", contains("미역국", "밥")))
					.andReturn().getResponse().getContentAsString();
			String patientBody = perform(get("/api/record/meal/foods"), patient1Token)
					.andReturn().getResponse().getContentAsString();

			assertThat(guardianBody).isEqualTo(patientBody);
		}

		@Test
		@DisplayName("다른 환자의 음식은 섞이지 않는다")
		void onlyThisPatient() throws Exception {
			perform(get(mealPath(patient1) + "/foods"), guardian1Token)
					.andExpect(jsonPath("$.data[*].name", containsInAnyOrder("밥", "미역국")));
		}

		@Test
		@DisplayName("보호자가 입력한 새 음식은 환자의 음식 목록에 쌓이고, 보호자의 음식은 생기지 않는다")
		void guardianFoodGoesToPatient() throws Exception {
			perform(post(mealPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽")), guardian1Token).andExpect(status().isOk());

			assertThat(foodCount(patient1)).isEqualTo(3);
			assertThat(foodCount(guardian1)).isZero();
			perform(get("/api/record/meal/foods"), patient1Token)
					.andExpect(jsonPath("$.data[*].name", containsInAnyOrder("밥", "미역국", "죽")));
			perform(get(mealPath(patient1) + "/foods"), guardian1Token)
					.andExpect(jsonPath("$.data[*].name", containsInAnyOrder("밥", "미역국", "죽")));
		}

		@Test
		@DisplayName("환자에게 이미 있는 음식은 새로 만들지 않고 재사용한다")
		void reuseExistingFood() throws Exception {
			perform(post(mealPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "미역국")), guardian1Token).andExpect(status().isOk());

			assertThat(foodCount(patient1)).isEqualTo(2);
			perform(get("/api/record/meal/foods"), patient1Token)
					.andExpect(jsonPath("$.data[*].name", contains("미역국", "밥")));
		}

		@Test
		@DisplayName("수정으로 넣은 음식도 환자의 음식 목록에 쌓인다")
		void editAddsFood() throws Exception {
			perform(put(mealPath(patient1) + "/" + patient1MealId).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "누룽지")), guardian1Token).andExpect(status().isOk());

			assertThat(foodCount(guardian1)).isZero();
			perform(get("/api/record/meal/foods"), patient1Token)
					.andExpect(jsonPath("$.data[*].name", containsInAnyOrder("밥", "미역국", "누룽지")));
		}

		@Test
		@DisplayName("보기만이면 음식 목록은 404·G007이다 (입력 화면에 들어갈 수 없으므로)")
		void viewCannotSeeFoods() throws Exception {
			setMealAccess(patient1Token, "VIEW");

			expectAccessDenied(perform(get(mealPath(patient1) + "/foods"), guardian1Token));
		}
	}

	// ===== 거부 =====

	@Nested
	@DisplayName("연결·역할이 맞지 않으면")
	class Denied {

		@BeforeEach
		void edit() throws Exception {
			setMealAccess(patient1Token, "EDIT");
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
		@DisplayName("환자가 연결을 해제한 다음 요청부터 404·G007이다")
		void afterPatientDisconnect(Endpoint endpoint) throws Exception {
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());

			perform(delete("/api/my-guardian"), patient1Token).andExpect(status().isOk());

			expectAccessDenied(call(endpoint, patient1, guardian1Token));
		}

		@Test
		@DisplayName("보호자가 연결을 해제한 다음 요청부터 404·G007이다")
		void afterGuardianDisconnect() throws Exception {
			perform(delete("/api/guardian/patients/" + patient1), guardian1Token).andExpect(status().isOk());

			for (Endpoint endpoint : Endpoint.values()) {
				expectAccessDenied(call(endpoint, patient1, guardian1Token));
			}
		}

		@Test
		@DisplayName("공개 범위를 수정 가능에서 보기만으로 줄이면 다음 요청부터 쓰기가 막힌다")
		void narrowedImmediately() throws Exception {
			perform(post(mealPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽")), guardian1Token).andExpect(status().isOk());

			setMealAccess(patient1Token, "VIEW");

			var before = snapshot();
			expectAccessDenied(perform(post(mealPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content(mealJson(today, "죽")), guardian1Token));
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());
			assertThat(snapshot()).isEqualTo(before);
		}

		@Test
		@DisplayName("공개 범위를 비공개로 줄이면 다음 요청부터 조회도 막힌다")
		void narrowedToPrivate() throws Exception {
			call(Endpoint.LIST, patient1, guardian1Token).andExpect(status().isOk());

			setMealAccess(patient1Token, "PRIVATE");

			expectAccessDenied(call(Endpoint.LIST, patient1, guardian1Token));
			expectAccessDenied(call(Endpoint.GET, patient1, guardian1Token));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("환자가 자기 id로 이 경로를 부르면 404·G007이다")
		void patientOwnPath(Endpoint endpoint) throws Exception {
			var before = snapshot();

			expectAccessDenied(call(endpoint, patient1, patient1Token));

			assertThat(snapshot()).isEqualTo(before);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Endpoint.class)
		@DisplayName("기타 계정이 부르면 404·G007이다")
		void otherRole(Endpoint endpoint) throws Exception {
			expectAccessDenied(call(endpoint, patient1, otherToken));
		}

		@Test
		@DisplayName("없는 환자 id는 404·G007이다")
		void missingPatient() throws Exception {
			for (Endpoint endpoint : Endpoint.values()) {
				expectAccessDenied(call(endpoint, Long.MAX_VALUE, guardian1Token));
			}
		}

		@Test
		@DisplayName("비공개면 없는 식사 id도 식사 404 문구가 아니라 G007 문구다")
		void privateHidesMissingMeal() throws Exception {
			setMealAccess(patient1Token, "PRIVATE");

			expectAccessDenied(perform(get(mealPath(patient1) + "/" + Long.MAX_VALUE), guardian1Token));
		}

		@Test
		@DisplayName("비공개면 from이 to보다 늦어도 400이 아니라 404·G007이다 (권한 검사가 먼저)")
		void privateHidesInvalidRange() throws Exception {
			setMealAccess(patient1Token, "PRIVATE");

			expectAccessDenied(perform(get(mealPath(patient1)).param("from", today.toString())
					.param("to", today.minusDays(1).toString()), guardian1Token));
		}

		@Test
		@DisplayName("토큰 없이 부르면 401이다")
		void noToken() throws Exception {
			mockMvc.perform(get(mealPath(patient1)).param("from", today.toString()).param("to", today.toString()))
					.andExpect(status().isUnauthorized());
			mockMvc.perform(get(mealPath(patient1) + "/foods")).andExpect(status().isUnauthorized());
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
			setMealAccess(patient1Token, level);
			var before = snapshot();

			perform(post(mealPath(patient1)).contentType(MediaType.APPLICATION_JSON)
					.content("{\"eatenAt\": \"%sT00:00:00\", \"foods\": []}".formatted(today)), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("음식을 입력해주세요."));
			perform(put(mealPath(patient1) + "/" + patient1MealId).contentType(MediaType.APPLICATION_JSON)
					.content("{\"foods\": [\"죽\"]}"), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("식사 시간은 필수입니다."));
			perform(post(mealPath(patient1)).contentType(MediaType.APPLICATION_JSON).content("{\"eatenAt\":"),
					guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			perform(get(mealPath(patient1)).param("from", today.toString()), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			perform(get(mealPath(patient1)).param("from", "2026-13-01").param("to", today.toString()), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			perform(get(mealPath(patient1) + "/abc"), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));
			perform(request(HttpMethod.GET, "/api/guardian/patients/abc/record/meal/foods"), guardian1Token)
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value(MSG_BAD_REQUEST));

			assertThat(snapshot()).isEqualTo(before);
		}
	}
}
