package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.CommunityComment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CommunityCommentRepository extends JpaRepository<CommunityComment, Long> {

	/**
	 * 여러 글의 보이는 댓글 수를 한 번의 GROUP BY로 센다. 목록 한 페이지의 글 id를 넘긴다. (design.md D6, 6.5)
	 * 삭제·숨김이 아닌 댓글과 답글을 센다. 부모가 지워지거나 숨겨져도 답글 자신이 보이면 센다 (4.2).
	 * 보이는 댓글이 없는 글은 결과에 없다. postIds가 비어 있으면 부르지 않는다.
	 */
	@Query("""
			select new com.gutlog.domain.community.repository.PostCommentCount(c.post.id, count(c))
			from CommunityComment c
			where c.post.id in :postIds
			  and c.deletedAt is null
			  and c.hiddenAt is null
			group by c.post.id
			""")
	List<PostCommentCount> countVisibleByPostIds(@Param("postIds") Collection<Long> postIds);

	/**
	 * 글의 댓글 목록을 만들 댓글과 답글을 작성자와 함께 한 번에 읽는다. id 오름차순(오래된 순)이다. (design.md 4.2, 5.3, 6.6, D5)
	 * 지운 최상위 댓글은 보이는 답글이 있으면 자리를 남겨야 해서 함께 읽는다. 지운 답글은 어디에도 보이지 않으므로 뺀다 (6.7).
	 * 숨김 여부와 자리 표시는 보는 사람에 따라 달라서 서비스가 판단한다.
	 */
	@Query("""
			select c from CommunityComment c join fetch c.author
			where c.post.id = :postId
			  and (c.deletedAt is null or c.parent is null)
			order by c.id
			""")
	List<CommunityComment> findAllForTree(@Param("postId") Long postId);

	/**
	 * 댓글 행을 SELECT ... FOR UPDATE로 잠그고 읽는다. 작성자의 수정·삭제에 쓴다. (design.md 6.1)
	 * 잠금을 기다리는 사이에 커밋된 숨김·삭제를 잠근 뒤의 값으로 판단하도록, 조건은 id만 걸고
	 * 삭제 여부는 서비스가 확인한다. 작성자·글을 fetch join하지 않는다 (조인한 행까지 잠기지 않게).
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from CommunityComment c where c.id = :id")
	Optional<CommunityComment> findByIdForUpdate(@Param("id") Long id);

	/**
	 * 최상위 댓글의 지우지 않은 답글을 작성자와 함께 오래된 순으로 읽는다. 댓글 수정 응답의 replies에 쓴다. (design.md 5.3, 6.7)
	 * 숨긴 답글은 보는 사람에 따라 달라서 서비스가 거른다.
	 */
	@Query("""
			select c from CommunityComment c join fetch c.author
			where c.parent.id = :parentId
			  and c.deletedAt is null
			order by c.id
			""")
	List<CommunityComment> findRepliesForTree(@Param("parentId") Long parentId);

	/**
	 * 관리자 신고 목록의 대상 댓글을 작성자·글과 함께 한 번에 읽는다. 글은 postId와 게시판을 채우는 데 쓴다. (design.md 5.5)
	 * 관리자는 숨기거나 지운 댓글의 내용도 보므로 숨김·삭제 조건을 걸지 않는다. ids가 비어 있으면 부르지 않는다.
	 */
	@Query("select c from CommunityComment c join fetch c.author join fetch c.post where c.id in :ids")
	List<CommunityComment> findAllWithAuthorAndPostByIdIn(@Param("ids") Collection<Long> ids);
}
