package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.community.entity.CommunityPost;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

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

	/**
	 * 게시판의 한 페이지 글을 id 내림차순(최신순)으로 작성자와 함께 읽는다. (design.md 5.2, 6.4, 6.7)
	 * 삭제한 글은 빼고, 숨긴 글은 viewerId가 작성자일 때만 넣는다. 조건은 countVisible과 같아야 한다.
	 * 작성자는 다대일이라 fetch join과 offset·개수 제한을 함께 써도 DB에서 잘린다.
	 * pageable의 offset은 int 범위 안이어야 한다. 서비스가 개수를 먼저 세어 범위 밖 page는 부르지 않는다.
	 */
	@Query("""
			select p from CommunityPost p join fetch p.author
			where p.board = :board
			  and p.deletedAt is null
			  and (p.hiddenAt is null or p.author.id = :viewerId)
			order by p.id desc
			""")
	List<CommunityPost> findPage(@Param("board") BoardType board,
								 @Param("viewerId") Long viewerId,
								 Pageable pageable);

	/**
	 * viewerId가 이 게시판 목록에서 볼 수 있는 글 수. findPage와 같은 조건이다. (design.md 5.2, 6.4)
	 * 숨긴 글은 작성자에게만 세어지므로 사람마다 다를 수 있다.
	 */
	@Query("""
			select count(p) from CommunityPost p
			where p.board = :board
			  and p.deletedAt is null
			  and (p.hiddenAt is null or p.author.id = :viewerId)
			""")
	long countVisible(@Param("board") BoardType board, @Param("viewerId") Long viewerId);

	/**
	 * 관리자 신고 목록의 대상 글을 작성자와 함께 한 번에 읽는다. (design.md 5.5)
	 * 관리자는 숨기거나 지운 글의 내용도 보므로 숨김·삭제 조건을 걸지 않는다. ids가 비어 있으면 부르지 않는다.
	 */
	@Query("select p from CommunityPost p join fetch p.author where p.id in :ids")
	List<CommunityPost> findAllWithAuthorByIdIn(@Param("ids") Collection<Long> ids);
}
