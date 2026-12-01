package com.gutlog.domain.record.common;

import com.gutlog.domain.record.bowel.entity.BowelRecord;
import com.gutlog.domain.record.bowel.entity.BristolType;
import com.gutlog.domain.record.meal.entity.MealRecord;
import com.gutlog.domain.record.medication.entity.DosageForm;
import com.gutlog.domain.record.medication.entity.MedicationLog;
import com.gutlog.domain.record.medication.entity.MedicationSchedule;
import com.gutlog.domain.record.medication.entity.Medicine;
import com.gutlog.domain.record.medication.entity.MedicineCategory;
import com.gutlog.domain.record.medication.entity.ScheduleType;
import com.gutlog.domain.record.medication.entity.UserMedicine;
import com.gutlog.domain.record.sleep.entity.SleepRecord;
import com.gutlog.domain.record.weight.entity.WeightRecord;
import com.gutlog.domain.user.entity.IbdType;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 기록 엔티티 6종의 작성자 저장·판단 단위 테스트 (G08, design.md 2장 기존 테이블 변경, 4.4, Q13).
 * 식사·배변·체중·수면은 기록의 user, 복용 기록·복용 일정은 복용 약(UserMedicine)의 user가 기록 주인이다.
 */
class RecordWriterEntityTest {

	private static final LocalDate DAY = LocalDate.of(2026, 10, 6);

	/** 엔티티 종류마다 다른 메서드를 같은 방식으로 부르기 위한 묶음 */
	record Kind(
			String name,
			Function<User, Object> create,
			BiConsumer<Object, User> mark,
			Predicate<Object> isWrittenByGuardian,
			Function<Object, User> lastWrittenBy
	) {
		@Override
		public String toString() {
			return name;
		}
	}

	private static User user(long id, Role role) {
		IbdType ibdType = role == Role.PATIENT ? IbdType.ULCERATIVE_COLITIS : null;
		User user = User.create("user" + id, "ENCODED", "사용자" + id, role, ibdType);
		ReflectionTestUtils.setField(user, "id", id);
		return user;
	}

	private static UserMedicine userMedicine(User owner) {
		Medicine medicine = Medicine.create("메살라진", "펜타사", DosageForm.TABLET, MedicineCategory.AMINOSALICYLATE);
		return UserMedicine.create(owner, medicine);
	}

	static Stream<Kind> kinds() {
		return Stream.of(
				new Kind("식사",
						owner -> MealRecord.create(owner, DAY.atTime(12, 0)),
						(r, w) -> ((MealRecord) r).markWrittenBy(w),
						r -> ((MealRecord) r).isWrittenByGuardian(),
						r -> ((MealRecord) r).getLastWrittenBy()),
				new Kind("배변",
						owner -> BowelRecord.create(owner, DAY.atTime(8, 0), false, BristolType.TYPE_4, 0, null),
						(r, w) -> ((BowelRecord) r).markWrittenBy(w),
						r -> ((BowelRecord) r).isWrittenByGuardian(),
						r -> ((BowelRecord) r).getLastWrittenBy()),
				new Kind("체중",
						owner -> WeightRecord.create(owner, DAY, new BigDecimal("60.0")),
						(r, w) -> ((WeightRecord) r).markWrittenBy(w),
						r -> ((WeightRecord) r).isWrittenByGuardian(),
						r -> ((WeightRecord) r).getLastWrittenBy()),
				new Kind("수면",
						owner -> SleepRecord.create(owner, DAY, 420),
						(r, w) -> ((SleepRecord) r).markWrittenBy(w),
						r -> ((SleepRecord) r).isWrittenByGuardian(),
						r -> ((SleepRecord) r).getLastWrittenBy()),
				new Kind("복용 기록",
						owner -> MedicationLog.create(userMedicine(owner), DAY, 1),
						(r, w) -> ((MedicationLog) r).markWrittenBy(w),
						r -> ((MedicationLog) r).isWrittenByGuardian(),
						r -> ((MedicationLog) r).getLastWrittenBy()),
				new Kind("복용 일정",
						owner -> MedicationSchedule.create(userMedicine(owner), DAY, ScheduleType.DAILY, 3, null, null, null),
						(r, w) -> ((MedicationSchedule) r).markWrittenBy(w),
						r -> ((MedicationSchedule) r).isWrittenByGuardian(),
						r -> ((MedicationSchedule) r).getLastWrittenBy())
		);
	}

	private final User owner = user(1L, Role.PATIENT);
	private final User guardian = user(2L, Role.GUARDIAN);

	@ParameterizedTest(name = "{0}")
	@MethodSource("kinds")
	@DisplayName("새로 만든 기록은 작성자가 NULL이고 환자 작성이다 (기존 행과 같다)")
	void newRecordHasNoWriter(Kind kind) {
		Object record = kind.create().apply(owner);

		assertThat(kind.lastWrittenBy().apply(record)).isNull();
		assertThat(kind.isWrittenByGuardian().test(record)).isFalse();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("kinds")
	@DisplayName("주인이 저장하면 작성자는 주인이고 환자 작성이다")
	void ownerWrites(Kind kind) {
		Object record = kind.create().apply(owner);
		kind.mark().accept(record, owner);

		assertThat(kind.lastWrittenBy().apply(record)).isSameAs(owner);
		assertThat(kind.isWrittenByGuardian().test(record)).isFalse();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("kinds")
	@DisplayName("보호자가 저장하면 작성자는 보호자이고 보호자 작성이다")
	void guardianWrites(Kind kind) {
		Object record = kind.create().apply(owner);
		kind.mark().accept(record, guardian);

		assertThat(kind.lastWrittenBy().apply(record)).isSameAs(guardian);
		assertThat(kind.isWrittenByGuardian().test(record)).isTrue();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("kinds")
	@DisplayName("Q13: 보호자가 쓴 뒤 주인이 다시 저장하면 표시가 사라진다 (마지막 저장 기준)")
	void ownerOverwritesGuardian(Kind kind) {
		Object record = kind.create().apply(owner);
		kind.mark().accept(record, guardian);
		kind.mark().accept(record, owner);

		assertThat(kind.lastWrittenBy().apply(record)).isSameAs(owner);
		assertThat(kind.isWrittenByGuardian().test(record)).isFalse();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("kinds")
	@DisplayName("Q13: 주인이 쓴 뒤 보호자가 다시 저장하면 보호자 작성이 된다 (마지막 저장 기준)")
	void guardianOverwritesOwner(Kind kind) {
		Object record = kind.create().apply(owner);
		kind.mark().accept(record, owner);
		kind.mark().accept(record, guardian);

		assertThat(kind.lastWrittenBy().apply(record)).isSameAs(guardian);
		assertThat(kind.isWrittenByGuardian().test(record)).isTrue();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("kinds")
	@DisplayName("주인과 같은 id의 다른 객체가 저장해도 환자 작성이다 (JPA 프록시 대비)")
	void ownerAsDifferentInstance(Kind kind) {
		Object record = kind.create().apply(owner);
		kind.mark().accept(record, user(1L, Role.PATIENT));

		assertThat(kind.isWrittenByGuardian().test(record)).isFalse();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("kinds")
	@DisplayName("다른 환자의 기록 판단은 각자의 주인 기준이다")
	void eachRecordUsesItsOwnOwner(Kind kind) {
		User otherOwner = user(3L, Role.PATIENT);
		Object mine = kind.create().apply(owner);
		Object others = kind.create().apply(otherOwner);
		kind.mark().accept(mine, owner);
		kind.mark().accept(others, owner);   // 내가 남의 기록을 저장한 경우

		assertThat(kind.isWrittenByGuardian().test(mine)).isFalse();
		assertThat(kind.isWrittenByGuardian().test(others)).isTrue();
	}
}
