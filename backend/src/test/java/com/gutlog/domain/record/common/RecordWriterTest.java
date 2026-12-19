package com.gutlog.domain.record.common;

import com.gutlog.domain.guardian.link.repository.GuardianCodeAttemptRepository;
import com.gutlog.domain.guardian.link.repository.GuardianInviteCodeRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkHistoryRepository;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.guardian.link.service.GuardianConnectService;
import com.gutlog.domain.guardian.link.service.GuardianInviteCodeService;
import com.gutlog.domain.guardian.link.service.GuardianLinkService;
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
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 기록 작성자 통합 테스트 (G08, design.md 2장 기존 테이블 변경, 3.4, 4.4, Q13, Q14, C3).
 *
 * - 응답의 writtenByGuardian / guardianWrittenDoses와 DB의 last_written_by_id를 함께 확인한다.
 * - 아직 보호자가 기록을 쓰는 API가 없어서(G10~G13), "보호자가 쓴 기록"과 "작성자 정보가 없는 기존 행"은
 *   환자 API로 만든 뒤 DB의 last_written_by_id를 직접 바꿔서 만든다.
 * - 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 * - "오늘"은 서버의 Clock 기준이다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RecordWriterTest {

	private static final String MEAL = "/api/record/meal";
	private static final String BOWEL = "/api/record/bowel";
	private static final String WEIGHT = "/api/record/weight";
	private static final String SLEEP = "/api/record/sleep";
	private static final String MY_MEDICINES = "/api/my-medicines";
	private static final String MEDICATION = "/api/record/medication";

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

	@Autowired GuardianInviteCodeService inviteCodeService;
	@Autowired GuardianConnectService connectService;
	@Autowired GuardianLinkService linkService;
	@Autowired GuardianInviteCodeRepository inviteCodeRepository;
	@Autowired GuardianLinkRepository linkRepository;
	@Autowired GuardianLinkHistoryRepository historyRepository;
	@Autowired GuardianCodeAttemptRepository attemptRepository;

	private String patientToken;
	private String otherToken;
	private Long patientId;
	private Long otherId;
	private Long guardianId;
	private LocalDate today;
	private long pentasaTabletId;

	@BeforeEach
	void setUp() throws Exception {
		patientToken = signupAndLogin("writerpatient", "환자", "PATIENT");
		otherToken = signupAndLogin("writerother", "다른환자", "PATIENT");
		signupAndLogin("writerguard", "보호자", "GUARDIAN");
		patientId = userId("writerpatient");
		otherId = userId("writerother");
		guardianId = userId("writerguard");
		today = LocalDate.now(clock);
		pentasaTabletId = medicineRepository
				.findByGenericNameAndBrandNameAndDosageForm("메살라진", "펜타사", DosageForm.TABLET).orElseThrow().getId();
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
		inviteCodeRepository.deleteAllInBatch();
		linkRepository.deleteAllInBatch();
		historyRepository.deleteAllInBatch();
		attemptRepository.deleteAllInBatch();
		userRepository.deleteAllInBatch();
	}

	// ===== 준비 도우미 =====

	private String signupAndLogin(String username, String nickname, String role) throws Exception {
		String ibdType = role.equals("PATIENT") ? ", \"ibdType\": \"CROHNS_DISEASE\"" : "";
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

	private Long userId(String username) {
		return userRepository.findByUsername(username).map(User::getId).orElseThrow();
	}

	private static long idOf(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	// --- 식사 ---

	private ResultActions postMeal(String token, String time) throws Exception {
		return mockMvc.perform(post(MEAL).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"eatenAt": "%sT%s", "foods": ["밥", "미역국"]}
						""".formatted(today, time)));
	}

	private ResultActions putMeal(String token, long id, String time) throws Exception {
		return mockMvc.perform(put(MEAL + "/" + id).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"eatenAt": "%sT%s", "foods": ["죽"]}
						""".formatted(today, time)));
	}

	private ResultActions getMeal(long id) throws Exception {
		return mockMvc.perform(get(MEAL + "/" + id).header("Authorization", patientToken));
	}

	private ResultActions listMeals() throws Exception {
		return mockMvc.perform(get(MEAL).header("Authorization", patientToken)
				.param("from", today.toString()).param("to", today.toString()));
	}

	// --- 배변 ---

	private ResultActions postBowel(String token, String time) throws Exception {
		return mockMvc.perform(post(BOWEL).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"bowelAt": "%sT%s", "bleeding": false, "bowelCondition": "TYPE_4", "painLevel": 1, "memo": "메모"}
						""".formatted(today, time)));
	}

	private ResultActions putBowel(String token, long id) throws Exception {
		return mockMvc.perform(put(BOWEL + "/" + id).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"bowelAt": "%sT09:30:00", "bleeding": true, "bowelCondition": "TYPE_6", "painLevel": 5, "memo": null}
						""".formatted(today)));
	}

	private ResultActions getBowel(long id) throws Exception {
		return mockMvc.perform(get(BOWEL + "/" + id).header("Authorization", patientToken));
	}

	private ResultActions listBowels() throws Exception {
		return mockMvc.perform(get(BOWEL).header("Authorization", patientToken)
				.param("from", today.toString()).param("to", today.toString()));
	}

	// --- 체중·수면 ---

	private ResultActions putWeight(String token, String weight) throws Exception {
		return mockMvc.perform(put(WEIGHT + "/" + today).header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON).content("{\"weight\": " + weight + "}"));
	}

	private ResultActions listWeights() throws Exception {
		return mockMvc.perform(get(WEIGHT).header("Authorization", patientToken)
				.param("from", today.toString()).param("to", today.toString()));
	}

	private ResultActions putSleep(String token, int minutes) throws Exception {
		return mockMvc.perform(put(SLEEP + "/" + today).header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON).content("{\"sleepMinutes\": " + minutes + "}"));
	}

	private ResultActions listSleeps() throws Exception {
		return mockMvc.perform(get(SLEEP).header("Authorization", patientToken)
				.param("from", today.toString()).param("to", today.toString()));
	}

	// --- 복약 ---

	private ResultActions registerMedicine(String token) throws Exception {
		return mockMvc.perform(post(MY_MEDICINES).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"medicineId": %d, "scheduleType": "DAILY", "dailyDoseCount": 3, "doseAmount": 1.5, "doseMemo": "식후"}
						""".formatted(pentasaTabletId)));
	}

	private ResultActions editMedicine(String token, long userMedicineId) throws Exception {
		return mockMvc.perform(put(MY_MEDICINES + "/" + userMedicineId).header("Authorization", token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"scheduleType": "DAILY", "dailyDoseCount": 2, "doseAmount": 1, "doseMemo": "식전"}
						"""));
	}

	private ResultActions myMedicines() throws Exception {
		return mockMvc.perform(get(MY_MEDICINES).header("Authorization", patientToken));
	}

	private ResultActions toggle(String token, long userMedicineId, int dose) throws Exception {
		return mockMvc.perform(post(MEDICATION + "/%d/%s/%d/toggle".formatted(userMedicineId, today, dose))
				.header("Authorization", token));
	}

	private ResultActions daily() throws Exception {
		return mockMvc.perform(get(MEDICATION + "/daily").param("date", today.toString())
				.header("Authorization", patientToken));
	}

	private ResultActions medicationLogs() throws Exception {
		return mockMvc.perform(get(MEDICATION).header("Authorization", patientToken)
				.param("from", today.toString()).param("to", today.toString()));
	}

	// ===== DB 도우미 (last_written_by_id) =====

	private Long writerOf(String table, long id) {
		return jdbc.queryForObject("select last_written_by_id from " + table + " where id = ?", Long.class, id);
	}

	private void setWriter(String table, long id, Long writerId) {
		assertThat(jdbc.update("update " + table + " set last_written_by_id = ? where id = ?", writerId, id)).isEqualTo(1);
	}

	/** 체중·수면은 날짜당 한 줄이라 사용자와 날짜로 찾는다. */
	private Long writerOfDaily(String table, long userId) {
		return jdbc.queryForObject("select last_written_by_id from " + table + " where user_id = ? and record_date = ?",
				Long.class, userId, today);
	}

	private void setDailyWriter(String table, long userId, Long writerId) {
		assertThat(jdbc.update("update " + table + " set last_written_by_id = ? where user_id = ? and record_date = ?",
				writerId, userId, today)).isEqualTo(1);
	}

	private Long writerOfDose(long userMedicineId, int dose) {
		return jdbc.queryForObject("select last_written_by_id from medication_log"
				+ " where user_medicine_id = ? and taken_date = ? and dose_number = ?", Long.class, userMedicineId, today, dose);
	}

	private void setDoseWriter(long userMedicineId, int dose, Long writerId) {
		assertThat(jdbc.update("update medication_log set last_written_by_id = ?"
				+ " where user_medicine_id = ? and taken_date = ? and dose_number = ?", writerId, userMedicineId, today, dose))
				.isEqualTo(1);
	}

	/** 현재 일정(effective_to IS NULL)의 작성자 */
	private Long writerOfCurrentSchedule(long userMedicineId) {
		return jdbc.queryForObject("select last_written_by_id from medication_schedule"
				+ " where user_medicine_id = ? and effective_to is null", Long.class, userMedicineId);
	}

	private void setCurrentScheduleWriter(long userMedicineId, Long writerId) {
		assertThat(jdbc.update("update medication_schedule set last_written_by_id = ?"
				+ " where user_medicine_id = ? and effective_to is null", writerId, userMedicineId)).isEqualTo(1);
	}

	/** 일정을 어제 시작한 것으로 바꾼다. 수정하면 덮어쓰지 않고 닫은 뒤 새 일정을 만든다. */
	private void startScheduleYesterday(long userMedicineId) {
		assertThat(jdbc.update("update medication_schedule set effective_from = ? where user_medicine_id = ?",
				today.minusDays(1), userMedicineId)).isEqualTo(1);
	}

	private int scheduleCount(long userMedicineId) {
		return jdbc.queryForObject("select count(*) from medication_schedule where user_medicine_id = ?",
				Integer.class, userMedicineId);
	}

	// ===== 환자 본인의 기록 =====

	@Nested
	@DisplayName("환자 본인이 저장한 기록은 환자 작성으로 저장·응답된다")
	class PatientWrites {

		@Test
		@DisplayName("식사: 등록·수정 응답이 false이고, DB 작성자는 환자다")
		void meal() throws Exception {
			long id = idOf(postMeal(patientToken, "12:00:00")
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false)));
			assertThat(writerOf("meal_record", id)).isEqualTo(patientId);

			putMeal(patientToken, id, "13:00:00")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));
			assertThat(writerOf("meal_record", id)).isEqualTo(patientId);

			getMeal(id).andExpect(jsonPath("$.data.writtenByGuardian").value(false));
			listMeals().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("배변: 등록·수정 응답이 false이고, DB 작성자는 환자다")
		void bowel() throws Exception {
			long id = idOf(postBowel(patientToken, "08:00:00")
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false)));
			assertThat(writerOf("bowel_record", id)).isEqualTo(patientId);

			putBowel(patientToken, id)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));
			assertThat(writerOf("bowel_record", id)).isEqualTo(patientId);

			getBowel(id).andExpect(jsonPath("$.data.writtenByGuardian").value(false));
			listBowels().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("체중: 새로 만들기·덮어쓰기 응답이 false이고, DB 작성자는 환자다")
		void weight() throws Exception {
			putWeight(patientToken, "60.5")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));
			assertThat(writerOfDaily("weight_record", patientId)).isEqualTo(patientId);

			putWeight(patientToken, "61")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));
			assertThat(writerOfDaily("weight_record", patientId)).isEqualTo(patientId);

			listWeights().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("수면: 새로 만들기·덮어쓰기 응답이 false이고, DB 작성자는 환자다")
		void sleep() throws Exception {
			putSleep(patientToken, 420)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));
			assertThat(writerOfDaily("sleep_record", patientId)).isEqualTo(patientId);

			putSleep(patientToken, 480)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));
			assertThat(writerOfDaily("sleep_record", patientId)).isEqualTo(patientId);

			listSleeps().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("내 약 등록: 응답과 목록이 false이고, 첫 일정의 DB 작성자는 환자다")
		void registerMedicine() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken)
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false)));

			assertThat(writerOfCurrentSchedule(id)).isEqualTo(patientId);
			myMedicines().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("내 약 수정(오늘 시작한 일정 덮어쓰기): 응답이 false이고, DB 작성자는 환자다")
		void editMedicineSameDay() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));

			editMedicine(patientToken, id)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(scheduleCount(id)).isEqualTo(1);
			assertThat(writerOfCurrentSchedule(id)).isEqualTo(patientId);
		}

		@Test
		@DisplayName("내 약 수정(새 일정 만들기): 새 현재 일정의 DB 작성자는 환자다")
		void editMedicineNewSchedule() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			startScheduleYesterday(id);

			editMedicine(patientToken, id)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(scheduleCount(id)).isEqualTo(2);
			assertThat(writerOfCurrentSchedule(id)).isEqualTo(patientId);
			myMedicines().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("복용 체크: DB 작성자는 환자이고, 일별 guardianWrittenDoses는 비고 기간 조회는 false다")
		void check() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));

			toggle(patientToken, id, 1).andExpect(status().isOk());

			assertThat(writerOfDose(id, 1)).isEqualTo(patientId);
			daily()
					.andExpect(jsonPath("$.data.medicines[0].takenDoses", contains(1)))
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", empty()));
			medicationLogs().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("복용 체크 복원(취소 후 다시 체크): DB 작성자는 환자다")
		void restore() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			toggle(patientToken, id, 1).andExpect(jsonPath("$.data.taken").value(true));
			toggle(patientToken, id, 1).andExpect(jsonPath("$.data.taken").value(false));

			toggle(patientToken, id, 1).andExpect(jsonPath("$.data.taken").value(true));

			assertThat(medicationLogRepository.count()).isEqualTo(1);   // 새로 넣지 않고 복원했다
			assertThat(writerOfDose(id, 1)).isEqualTo(patientId);
			daily().andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", empty()));
		}

		@Test
		@DisplayName("두 환자가 각각 저장하면 DB 작성자는 각자 자신이다")
		void eachPatientIsOwnWriter() throws Exception {
			long mine = idOf(postMeal(patientToken, "12:00:00"));
			long others = idOf(postMeal(otherToken, "12:00:00"));
			putWeight(patientToken, "60").andExpect(status().isOk());
			putWeight(otherToken, "80").andExpect(status().isOk());

			assertThat(writerOf("meal_record", mine)).isEqualTo(patientId);
			assertThat(writerOf("meal_record", others)).isEqualTo(otherId);
			assertThat(writerOfDaily("weight_record", patientId)).isEqualTo(patientId);
			assertThat(writerOfDaily("weight_record", otherId)).isEqualTo(otherId);
		}
	}

	// ===== 기존 행 =====

	@Nested
	@DisplayName("기존 행(작성자 NULL)은 환자 작성으로 응답된다")
	class LegacyRows {

		@Test
		@DisplayName("식사·배변: 단건·기간 조회가 false다")
		void mealAndBowel() throws Exception {
			long meal = idOf(postMeal(patientToken, "12:00:00"));
			long bowel = idOf(postBowel(patientToken, "08:00:00"));
			setWriter("meal_record", meal, null);
			setWriter("bowel_record", bowel, null);

			getMeal(meal).andExpect(status().isOk()).andExpect(jsonPath("$.data.writtenByGuardian").value(false));
			listMeals().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
			getBowel(bowel).andExpect(status().isOk()).andExpect(jsonPath("$.data.writtenByGuardian").value(false));
			listBowels().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("체중·수면: 기간 조회가 false다")
		void weightAndSleep() throws Exception {
			putWeight(patientToken, "60").andExpect(status().isOk());
			putSleep(patientToken, 420).andExpect(status().isOk());
			setDailyWriter("weight_record", patientId, null);
			setDailyWriter("sleep_record", patientId, null);

			listWeights().andExpect(status().isOk()).andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
			listSleeps().andExpect(status().isOk()).andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("복약: 내 약 목록·일별·기간 조회가 false 또는 빈 목록이다")
		void medication() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			toggle(patientToken, id, 1).andExpect(status().isOk());
			setCurrentScheduleWriter(id, null);
			setDoseWriter(id, 1, null);

			myMedicines().andExpect(status().isOk()).andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
			daily()
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.medicines[0].takenDoses", contains(1)))
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", empty()));
			medicationLogs().andExpect(status().isOk()).andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("환자가 기존 행을 다시 저장하면 작성자가 환자로 채워진다")
		void resaveFillsWriter() throws Exception {
			long meal = idOf(postMeal(patientToken, "12:00:00"));
			long bowel = idOf(postBowel(patientToken, "08:00:00"));
			putWeight(patientToken, "60").andExpect(status().isOk());
			putSleep(patientToken, 420).andExpect(status().isOk());
			long medicine = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			setWriter("meal_record", meal, null);
			setWriter("bowel_record", bowel, null);
			setDailyWriter("weight_record", patientId, null);
			setDailyWriter("sleep_record", patientId, null);
			setCurrentScheduleWriter(medicine, null);

			putMeal(patientToken, meal, "13:00:00").andExpect(status().isOk());
			putBowel(patientToken, bowel).andExpect(status().isOk());
			putWeight(patientToken, "61").andExpect(status().isOk());
			putSleep(patientToken, 480).andExpect(status().isOk());
			editMedicine(patientToken, medicine).andExpect(status().isOk());

			assertThat(writerOf("meal_record", meal)).isEqualTo(patientId);
			assertThat(writerOf("bowel_record", bowel)).isEqualTo(patientId);
			assertThat(writerOfDaily("weight_record", patientId)).isEqualTo(patientId);
			assertThat(writerOfDaily("sleep_record", patientId)).isEqualTo(patientId);
			assertThat(writerOfCurrentSchedule(medicine)).isEqualTo(patientId);
		}
	}

	// ===== 보호자가 쓴 기록 (Q13) =====

	@Nested
	@DisplayName("보호자가 마지막으로 저장한 기록 (Q13)")
	class GuardianWritten {

		@Test
		@DisplayName("식사·배변: 단건·기간 조회가 true다")
		void showMealAndBowel() throws Exception {
			long meal = idOf(postMeal(patientToken, "12:00:00"));
			long bowel = idOf(postBowel(patientToken, "08:00:00"));
			setWriter("meal_record", meal, guardianId);
			setWriter("bowel_record", bowel, guardianId);

			getMeal(meal).andExpect(jsonPath("$.data.writtenByGuardian").value(true));
			listMeals().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
			getBowel(bowel).andExpect(jsonPath("$.data.writtenByGuardian").value(true));
			listBowels().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("기간 조회에서 보호자가 쓴 것만 true이고 나머지는 false다")
		void mixedInPeriod() throws Exception {
			long first = idOf(postMeal(patientToken, "08:00:00"));
			idOf(postMeal(patientToken, "12:00:00"));
			long third = idOf(postMeal(patientToken, "18:00:00"));
			setWriter("meal_record", first, guardianId);
			setWriter("meal_record", third, null);

			listMeals()
					.andExpect(jsonPath("$.data", hasSize(3)))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(true))
					.andExpect(jsonPath("$.data[1].writtenByGuardian").value(false))
					.andExpect(jsonPath("$.data[2].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("식사: 환자가 수정하면 false가 되고 DB 작성자는 환자다")
		void patientEditsMeal() throws Exception {
			long id = idOf(postMeal(patientToken, "12:00:00"));
			setWriter("meal_record", id, guardianId);

			putMeal(patientToken, id, "13:00:00")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(writerOf("meal_record", id)).isEqualTo(patientId);
			getMeal(id).andExpect(jsonPath("$.data.writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("배변: 환자가 수정하면 false가 되고 DB 작성자는 환자다")
		void patientEditsBowel() throws Exception {
			long id = idOf(postBowel(patientToken, "08:00:00"));
			setWriter("bowel_record", id, guardianId);

			putBowel(patientToken, id)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(writerOf("bowel_record", id)).isEqualTo(patientId);
			getBowel(id).andExpect(jsonPath("$.data.writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("체중: 조회가 true이고, 환자가 덮어쓰면 false가 되며 DB 작성자는 환자다")
		void patientOverwritesWeight() throws Exception {
			putWeight(patientToken, "60").andExpect(status().isOk());
			setDailyWriter("weight_record", patientId, guardianId);
			listWeights().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));

			putWeight(patientToken, "61")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(weightRecordRepository.count()).isEqualTo(1);
			assertThat(writerOfDaily("weight_record", patientId)).isEqualTo(patientId);
			listWeights().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("체중: 값이 같아도 환자가 다시 저장하면 false가 된다")
		void patientOverwritesWeightWithSameValue() throws Exception {
			putWeight(patientToken, "60").andExpect(status().isOk());
			setDailyWriter("weight_record", patientId, guardianId);

			putWeight(patientToken, "60")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(writerOfDaily("weight_record", patientId)).isEqualTo(patientId);
		}

		@Test
		@DisplayName("수면: 조회가 true이고, 환자가 덮어쓰면 false가 되며 DB 작성자는 환자다")
		void patientOverwritesSleep() throws Exception {
			putSleep(patientToken, 420).andExpect(status().isOk());
			setDailyWriter("sleep_record", patientId, guardianId);
			listSleeps().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));

			putSleep(patientToken, 480)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(sleepRecordRepository.count()).isEqualTo(1);
			assertThat(writerOfDaily("sleep_record", patientId)).isEqualTo(patientId);
			listSleeps().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("수면: 값이 같아도 환자가 다시 저장하면 false가 된다")
		void patientOverwritesSleepWithSameValue() throws Exception {
			putSleep(patientToken, 420).andExpect(status().isOk());
			setDailyWriter("sleep_record", patientId, guardianId);

			putSleep(patientToken, 420)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(writerOfDaily("sleep_record", patientId)).isEqualTo(patientId);
		}

		@Test
		@DisplayName("복용 체크: 보호자가 체크한 회차만 guardianWrittenDoses에 들어가고 기간 조회도 그 회차만 true다")
		void guardianCheckedDose() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			toggle(patientToken, id, 1).andExpect(status().isOk());
			toggle(patientToken, id, 2).andExpect(status().isOk());
			setDoseWriter(id, 1, guardianId);

			daily()
					.andExpect(jsonPath("$.data.medicines[0].takenDoses", contains(1, 2)))
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", contains(1)));
			medicationLogs()
					.andExpect(jsonPath("$.data", hasSize(2)))
					.andExpect(jsonPath("$.data[?(@.doseNumber == 1)].writtenByGuardian", contains(true)))
					.andExpect(jsonPath("$.data[?(@.doseNumber == 2)].writtenByGuardian", contains(false)));
		}

		@Test
		@DisplayName("복용 체크: 보호자가 모든 회차를 체크했으면 guardianWrittenDoses가 takenDoses와 같다")
		void guardianCheckedAllDoses() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			for (int dose = 1; dose <= 3; dose++) {
				toggle(patientToken, id, dose).andExpect(status().isOk());
				setDoseWriter(id, dose, guardianId);
			}

			daily()
					.andExpect(jsonPath("$.data.medicines[0].takenDoses", contains(1, 2, 3)))
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", contains(1, 2, 3)));
		}

		@Test
		@DisplayName("복용 체크: 보호자가 체크한 회차를 환자가 취소하면 두 목록 모두에서 빠진다")
		void patientUnchecksGuardianDose() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			toggle(patientToken, id, 1).andExpect(status().isOk());
			setDoseWriter(id, 1, guardianId);

			toggle(patientToken, id, 1).andExpect(jsonPath("$.data.taken").value(false));

			daily()
					.andExpect(jsonPath("$.data.medicines[0].takenDoses", empty()))
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", empty()));
			medicationLogs().andExpect(jsonPath("$.data", empty()));
		}

		@Test
		@DisplayName("복용 체크 복원: 보호자가 체크했다가 취소된 회차를 환자가 다시 체크하면 환자 작성이다")
		void patientRestoresGuardianDose() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			toggle(patientToken, id, 1).andExpect(status().isOk());
			setDoseWriter(id, 1, guardianId);
			toggle(patientToken, id, 1).andExpect(jsonPath("$.data.taken").value(false));

			toggle(patientToken, id, 1).andExpect(jsonPath("$.data.taken").value(true));

			assertThat(medicationLogRepository.count()).isEqualTo(1);   // 새로 넣지 않고 복원했다
			assertThat(writerOfDose(id, 1)).isEqualTo(patientId);
			daily()
					.andExpect(jsonPath("$.data.medicines[0].takenDoses", contains(1)))
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", empty()));
			medicationLogs().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("복용 체크: 오늘 끊은 약도 보호자가 체크한 회차가 일별 조회에 보인다")
		void stoppedTodayStillShowsGuardianDose() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			toggle(patientToken, id, 1).andExpect(status().isOk());
			setDoseWriter(id, 1, guardianId);

			mockMvc.perform(delete(MY_MEDICINES + "/" + id).header("Authorization", patientToken))
					.andExpect(status().isOk());

			daily()
					.andExpect(jsonPath("$.data.medicines", hasSize(1)))
					.andExpect(jsonPath("$.data.medicines[0].stopped").value(true))
					.andExpect(jsonPath("$.data.medicines[0].takenDoses", contains(1)))
					.andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", contains(1)));
		}

		@Test
		@DisplayName("내 약: 목록이 true이고, 환자가 수정(오늘 시작한 일정 덮어쓰기)하면 false가 된다")
		void patientEditsMedicineSameDay() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			setCurrentScheduleWriter(id, guardianId);
			myMedicines().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));

			editMedicine(patientToken, id)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(scheduleCount(id)).isEqualTo(1);
			assertThat(writerOfCurrentSchedule(id)).isEqualTo(patientId);
			myMedicines().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("내 약: 환자가 수정(새 일정 만들기)하면 새 현재 일정 기준으로 false가 된다")
		void patientEditsMedicineNewSchedule() throws Exception {
			long id = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			startScheduleYesterday(id);
			setCurrentScheduleWriter(id, guardianId);

			editMedicine(patientToken, id)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.data.writtenByGuardian").value(false));

			assertThat(scheduleCount(id)).isEqualTo(2);
			assertThat(writerOfCurrentSchedule(id)).isEqualTo(patientId);
			myMedicines().andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}

		@Test
		@DisplayName("다른 환자의 기록은 영향을 받지 않는다")
		void otherPatientUnaffected() throws Exception {
			long mine = idOf(postMeal(patientToken, "12:00:00"));
			idOf(postMeal(otherToken, "12:00:00"));
			setWriter("meal_record", mine, guardianId);

			listMeals().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
			mockMvc.perform(get(MEAL).header("Authorization", otherToken)
							.param("from", today.toString()).param("to", today.toString()))
					.andExpect(jsonPath("$.data", hasSize(1)))
					.andExpect(jsonPath("$.data[0].writtenByGuardian").value(false));
		}
	}

	// ===== 해제 후 유지 (Q14) =====

	@Nested
	@DisplayName("Q14: 연결을 해제해도 보호자 작성 표시는 유지된다")
	class AfterDisconnect {

		/** 5종과 내 약을 만들고 모두 보호자 작성으로 바꾼다. 연결은 실제 서비스로 한다. */
		private long prepareGuardianWrittenRecords() throws Exception {
			String code = inviteCodeService.issueInviteCode(patientId).code();
			connectService.connect(guardianId, code);

			long meal = idOf(postMeal(patientToken, "12:00:00"));
			long bowel = idOf(postBowel(patientToken, "08:00:00"));
			putWeight(patientToken, "60").andExpect(status().isOk());
			putSleep(patientToken, 420).andExpect(status().isOk());
			long medicine = idOf(RecordWriterTest.this.registerMedicine(patientToken));
			toggle(patientToken, medicine, 1).andExpect(status().isOk());

			setWriter("meal_record", meal, guardianId);
			setWriter("bowel_record", bowel, guardianId);
			setDailyWriter("weight_record", patientId, guardianId);
			setDailyWriter("sleep_record", patientId, guardianId);
			setCurrentScheduleWriter(medicine, guardianId);
			setDoseWriter(medicine, 1, guardianId);
			return medicine;
		}

		private void assertAllStillGuardianWritten() throws Exception {
			assertThat(linkRepository.count()).isZero();
			listMeals().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
			listBowels().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
			listWeights().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
			listSleeps().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
			myMedicines().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
			daily().andExpect(jsonPath("$.data.medicines[0].guardianWrittenDoses", contains(1)));
			medicationLogs().andExpect(jsonPath("$.data[0].writtenByGuardian").value(true));
		}

		@Test
		@DisplayName("환자가 해제한 뒤에도 true다")
		void patientDisconnects() throws Exception {
			long medicine = prepareGuardianWrittenRecords();

			linkService.disconnectMyGuardian(patientId);

			assertAllStillGuardianWritten();
			assertThat(writerOfCurrentSchedule(medicine)).isEqualTo(guardianId);
		}

		@Test
		@DisplayName("보호자가 해제한 뒤에도 true다")
		void guardianDisconnects() throws Exception {
			long medicine = prepareGuardianWrittenRecords();

			linkService.disconnectPatient(guardianId, patientId);

			assertAllStillGuardianWritten();
			assertThat(writerOfDose(medicine, 1)).isEqualTo(guardianId);
		}
	}
}
