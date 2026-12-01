package com.gutlog.domain.record.common;

import com.gutlog.domain.record.bowel.entity.BowelRecord;
import com.gutlog.domain.record.bowel.entity.BristolType;
import com.gutlog.domain.record.bowel.repository.BowelRecordRepository;
import com.gutlog.domain.record.bowel.service.BowelService;
import com.gutlog.domain.record.meal.entity.Food;
import com.gutlog.domain.record.meal.entity.MealFood;
import com.gutlog.domain.record.meal.entity.MealRecord;
import com.gutlog.domain.record.meal.repository.FoodRepository;
import com.gutlog.domain.record.meal.repository.MealFoodRepository;
import com.gutlog.domain.record.meal.repository.MealRecordRepository;
import com.gutlog.domain.record.meal.service.MealRecordService;
import com.gutlog.domain.record.medication.entity.DosageForm;
import com.gutlog.domain.record.medication.entity.MedicationLog;
import com.gutlog.domain.record.medication.entity.MedicationSchedule;
import com.gutlog.domain.record.medication.entity.Medicine;
import com.gutlog.domain.record.medication.entity.MedicineCategory;
import com.gutlog.domain.record.medication.entity.ScheduleType;
import com.gutlog.domain.record.medication.entity.UserMedicine;
import com.gutlog.domain.record.medication.repository.MedicationLogRepository;
import com.gutlog.domain.record.medication.repository.MedicationScheduleRepository;
import com.gutlog.domain.record.medication.repository.MedicineRepository;
import com.gutlog.domain.record.medication.repository.UserMedicineRepository;
import com.gutlog.domain.record.medication.service.MedicationLogService;
import com.gutlog.domain.record.medication.service.UserMedicineService;
import com.gutlog.domain.record.sleep.entity.SleepRecord;
import com.gutlog.domain.record.sleep.repository.SleepRecordRepository;
import com.gutlog.domain.record.sleep.service.SleepService;
import com.gutlog.domain.record.weight.entity.WeightRecord;
import com.gutlog.domain.record.weight.repository.WeightRecordRepository;
import com.gutlog.domain.record.weight.service.WeightService;
import com.gutlog.domain.user.entity.IbdType;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.config.ClockConfig;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 작성자 판단이 조회 SQL 수를 늘리지 않는지 확인한다 (G08, design.md 3.4, 4.4).
 * writtenByGuardian은 작성자와 기록 주인의 id만 비교하므로, 기록마다 users를 따로 읽으면 안 된다.
 *
 * 같은 조회를 "기록 1개(환자 작성)"인 환자와 "기록 5개(보호자·환자·NULL 작성자가 섞임)"인 환자에게 해서
 * SQL 수가 같은지 본다. 기록 수만큼 늘어나면 N+1이다.
 */
@DataJpaTest
@Import({MealRecordService.class, BowelService.class, WeightService.class, SleepService.class,
		MedicationLogService.class, UserMedicineService.class, ClockConfig.class})
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class RecordWriterQueryCountTest {

	private static final LocalDate DAY = LocalDate.of(2026, 10, 6);
	private static final int MANY = 5;

	@Autowired MealRecordService mealRecordService;
	@Autowired BowelService bowelService;
	@Autowired WeightService weightService;
	@Autowired SleepService sleepService;
	@Autowired MedicationLogService medicationLogService;
	@Autowired UserMedicineService userMedicineService;

	@Autowired UserRepository userRepository;
	@Autowired MealRecordRepository mealRecordRepository;
	@Autowired FoodRepository foodRepository;
	@Autowired MealFoodRepository mealFoodRepository;
	@Autowired BowelRecordRepository bowelRecordRepository;
	@Autowired WeightRecordRepository weightRecordRepository;
	@Autowired SleepRecordRepository sleepRecordRepository;
	@Autowired MedicineRepository medicineRepository;
	@Autowired UserMedicineRepository userMedicineRepository;
	@Autowired MedicationScheduleRepository scheduleRepository;
	@Autowired MedicationLogRepository medicationLogRepository;
	@Autowired EntityManager em;

	private Statistics statistics;
	private User single;      // 기록 1개, 환자 작성
	private User many;        // 기록 MANY개, 작성자가 섞임
	private User guardian1;
	private User guardian2;
	private int medicineSeq;

	@BeforeEach
	void setUp() {
		statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
		single = userRepository.save(User.create("single", "ENCODED", "하나", Role.PATIENT, IbdType.ULCERATIVE_COLITIS));
		many = userRepository.save(User.create("many", "ENCODED", "여럿", Role.PATIENT, IbdType.ULCERATIVE_COLITIS));
		guardian1 = userRepository.save(User.create("guard1", "ENCODED", "보호자1", Role.GUARDIAN, null));
		guardian2 = userRepository.save(User.create("guard2", "ENCODED", "보호자2", Role.GUARDIAN, null));
	}

	/** i번째 기록의 작성자: 보호자1, 보호자2, 주인, NULL을 돌아가며 쓴다. 1개뿐이면 주인이다. */
	private User writerFor(User owner, int i, int count) {
		if (count == 1) {
			return owner;
		}
		return switch (i % 4) {
			case 0 -> guardian1;
			case 1 -> guardian2;
			case 2 -> owner;
			default -> null;
		};
	}

	private void saveRecords(User owner, int count) {
		Food rice = foodRepository.save(Food.create(owner, "밥"));
		for (int i = 0; i < count; i++) {
			User writer = writerFor(owner, i, count);

			MealRecord meal = MealRecord.create(owner, DAY.atTime(7, 0).plusMinutes(30L * i));
			meal.markWrittenBy(writer);
			mealRecordRepository.save(meal);
			mealFoodRepository.save(MealFood.of(rice, meal));

			BowelRecord bowel = BowelRecord.create(owner, DAY.atTime(8, 0).plusMinutes(30L * i), false, BristolType.TYPE_4, 0, null);
			bowel.markWrittenBy(writer);
			bowelRecordRepository.save(bowel);

			WeightRecord weight = WeightRecord.create(owner, DAY.minusDays(i), new BigDecimal("60.0"));
			weight.markWrittenBy(writer);
			weightRecordRepository.save(weight);

			SleepRecord sleep = SleepRecord.create(owner, DAY.minusDays(i), 420);
			sleep.markWrittenBy(writer);
			sleepRecordRepository.save(sleep);

			Medicine medicine = medicineRepository.save(Medicine.create(
					"성분" + medicineSeq, "약" + medicineSeq++, DosageForm.TABLET, MedicineCategory.AMINOSALICYLATE));
			UserMedicine userMedicine = userMedicineRepository.save(UserMedicine.create(owner, medicine));
			MedicationSchedule schedule = MedicationSchedule.create(userMedicine, DAY, ScheduleType.DAILY, 3, null, null, null);
			schedule.markWrittenBy(writer);
			scheduleRepository.save(schedule);
			MedicationLog log = MedicationLog.create(userMedicine, DAY, 1);
			log.markWrittenBy(writer);
			medicationLogRepository.save(log);
		}
	}

	/** 1차 캐시를 비우고 통계를 초기화한 뒤 조회를 실행하고, 실제로 나간 SQL 수를 돌려준다. */
	private long countStatements(Runnable query) {
		em.flush();
		em.clear();
		statistics.clear();
		query.run();
		return statistics.getPrepareStatementCount();
	}

	private void assertSameStatements(String name, java.util.function.Function<User, List<?>> query) {
		saveRecords(single, 1);
		saveRecords(many, MANY);

		List<?>[] results = new List<?>[2];
		long singleCount = countStatements(() -> results[0] = query.apply(single));
		long manyCount = countStatements(() -> results[1] = query.apply(many));

		assertThat(results[0]).as("%s 결과 수", name).hasSize(1);
		assertThat(results[1]).as("%s 결과 수", name).hasSize(MANY);
		assertThat(manyCount)
				.as("%s: 기록 %d개(작성자 섞임)의 SQL 수는 기록 1개와 같아야 한다", name, MANY)
				.isEqualTo(singleCount);
	}

	@Test
	@DisplayName("식사 기간 조회")
	void mealPeriod() {
		assertSameStatements("식사 기간 조회", user -> mealRecordService.getAllMealRecordByPeriod(user.getId(), DAY, DAY));
	}

	@Test
	@DisplayName("배변 기간 조회")
	void bowelPeriod() {
		assertSameStatements("배변 기간 조회", user -> bowelService.getAllBowelRecordsByPeriod(user.getId(), DAY, DAY));
	}

	@Test
	@DisplayName("체중 기간 조회")
	void weightPeriod() {
		assertSameStatements("체중 기간 조회",
				user -> weightService.getWeightRecordsByPeriod(user.getId(), DAY.minusDays(MANY), DAY));
	}

	@Test
	@DisplayName("수면 기간 조회")
	void sleepPeriod() {
		assertSameStatements("수면 기간 조회",
				user -> sleepService.getSleepRecordsByPeriod(user.getId(), DAY.minusDays(MANY), DAY));
	}

	@Test
	@DisplayName("복용 기록 기간 조회")
	void medicationPeriod() {
		assertSameStatements("복용 기록 기간 조회",
				user -> medicationLogService.getMedicationLogsByPeriod(user.getId(), DAY, DAY));
	}

	@Test
	@DisplayName("복약 일별 조회 (guardianWrittenDoses)")
	void dailyMedication() {
		assertSameStatements("복약 일별 조회",
				user -> medicationLogService.getDailyMedication(user.getId(), DAY).medicines());
	}

	@Test
	@DisplayName("내 약 목록")
	void myMedicines() {
		assertSameStatements("내 약 목록", user -> userMedicineService.getMyMedicines(user.getId()));
	}
}
