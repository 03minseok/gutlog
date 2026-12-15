package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.CommunityComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/** 조회·잠금 메서드는 쓰는 항목(C06~C08)에서 추가한다. */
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
}
