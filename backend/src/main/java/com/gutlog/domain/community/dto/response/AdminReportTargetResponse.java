package com.gutlog.domain.community.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.community.entity.ReportReason;
import com.gutlog.domain.community.entity.ReportTargetType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 관리자 신고 목록의 한 줄. 신고를 대상별로 묶는다 (design.md 5.5, Q19).
 * 관리자는 숨기거나 지운 대상의 내용도 본다. title은 글일 때만 있고, postId·board는 댓글이면 그 댓글이 달린 글의 값이다.
 * pendingCount는 처리 대기 신고 수다. reasonCounts·otherDetails·lastReportedAt은 기각되지 않은 신고(PENDING·ACCEPTED)로 만든다.
 * reasonCounts에는 사유 5개가 0건까지 모두 들어간다. otherDetails는 기타 사유의 상세 내용을 오래된 순으로 담고, 신고자는 담지 않는다.
 */
public record AdminReportTargetResponse(
		ReportTargetType targetType,
		Long targetId,
		Long postId,
		BoardType board,
		String title,
		String content,
		AuthorResponse author,
		boolean hidden,
		boolean deleted,
		long pendingCount,
		Map<ReportReason, Long> reasonCounts,
		List<String> otherDetails,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
		LocalDateTime lastReportedAt
) {
}
