package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.CommunityPost;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** 목록·집계 메서드는 쓰는 항목(C05~C08)에서 추가한다. */
@Repository
public interface CommunityPostRepository extends JpaRepository<CommunityPost, Long> {

	/** 삭제되지 않은 글을 작성자와 함께 읽는다. 숨김 여부는 서비스가 판단한다. (design.md 4.1, 6.7) */
	@EntityGraph(attributePaths = "author")
	Optional<CommunityPost> findByIdAndDeletedAtIsNull(Long id);

	/**
	 * 글 행을 SELECT ... FOR UPDATE로 잠그고 읽는다. 작성자의 수정·삭제에 쓴다. (design.md 6.1)
	 * 잠금을 기다리는 사이에 커밋된 숨김·삭제를 잠근 뒤의 값으로 판단하도록, 조건은 id만 걸고
	 * 삭제 여부는 서비스가 확인한다.
	 * 작성자를 fetch join하지 않는다. 조인과 함께 잠그면 DB에 따라 users 행까지 잠길 수 있다.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from CommunityPost p where p.id = :id")
	Optional<CommunityPost> findByIdForUpdate(@Param("id") Long id);
}
