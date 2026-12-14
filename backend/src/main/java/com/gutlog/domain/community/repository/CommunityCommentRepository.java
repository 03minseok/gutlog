package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.CommunityComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** 조회·잠금·집계 메서드는 쓰는 항목(C04~C08)에서 추가한다. */
@Repository
public interface CommunityCommentRepository extends JpaRepository<CommunityComment, Long> {
}
