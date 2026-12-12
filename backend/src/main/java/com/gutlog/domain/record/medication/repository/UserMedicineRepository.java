package com.gutlog.domain.record.medication.repository;

import com.gutlog.domain.record.medication.entity.UserMedicine;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserMedicineRepository extends JpaRepository<UserMedicine, Long> {

	/** 내 복용 약 목록 (끊지 않은 약). 약 정보까지 한 번에 */
	@Query("""
			select um from UserMedicine um
			join fetch um.medicine
			where um.user.id = :userId and um.deleted = false
			order by um.id asc
			""")
	List<UserMedicine> findActiveWithMedicine(@Param("userId") Long userId);

	/**
	 * 그날 복용 중이던 약: 그날이 끝나기 전에 등록했고, 아직 안 끊었거나 그날이 끝난 뒤에 끊었다.
	 * dayEnd = 조회 날짜 + 1일 00:00
	 */
	@Query("""
			select um from UserMedicine um
			join fetch um.medicine
			where um.user.id = :userId
			and um.createdAt < :dayEnd
			and (um.deleted = false or um.deletedAt >= :dayEnd)
			order by um.id asc
			""")
	List<UserMedicine> findInUseOn(@Param("userId") Long userId, @Param("dayEnd") LocalDateTime dayEnd);

	boolean existsByUserIdAndMedicineIdAndDeletedFalse(Long userId, Long medicineId);

	/**
	 * 복용 약 행을 SELECT ... FOR UPDATE로 잠그고 읽는다. 트랜잭션이 끝날 때까지 같은 행을 잠그려는 요청은 기다린다.
	 * 환자와 보호자가 같은 약을 동시에 수정·중단해도 한 명씩 처리해 현재 일정을 1개로 지킬 때 쓴다. (design.md 5.4, C6)
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select um from UserMedicine um where um.id = :id")
	Optional<UserMedicine> findByIdForUpdate(@Param("id") Long id);
}
