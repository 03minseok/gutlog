package com.gutlog.domain.community.service;

import com.gutlog.domain.community.dto.request.ReportCreateRequest;
import com.gutlog.domain.community.entity.CommunityComment;
import com.gutlog.domain.community.entity.CommunityPost;
import com.gutlog.domain.community.entity.CommunityReport;
import com.gutlog.domain.community.entity.ReportReason;
import com.gutlog.domain.community.entity.ReportStatus;
import com.gutlog.domain.community.repository.CommunityCommentRepository;
import com.gutlog.domain.community.repository.CommunityPostRepository;
import com.gutlog.domain.community.repository.CommunityReportRepository;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.exception.BusinessException;
import com.gutlog.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 글·댓글 신고 접수와 대기 신고 3건 자동 숨김. (design.md 5.4, 6.1, 6.2, 6.3, D10, D11, Q16, Q17)
 * 신고하는 사람이 볼 수 없는 대상은 없는 대상과 같이 404다. 게시판 권한은 CommunityAccessChecker만으로 판단한다 (3.1).
 * 역할·관리자 여부는 요청마다 DB의 사용자 행으로 판단한다 (D2).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommunityReportService {
	/** 대상의 처리 대기 신고가 이 수가 되면 숨긴다 (D10) */
	private static final long AUTO_HIDE_THRESHOLD = 3;

	private final CommunityReportRepository reportRepository;
	private final CommunityPostRepository postRepository;
	private final CommunityCommentRepository commentRepository;
	private final UserRepository userRepository;
	private final CommunityAccessChecker accessChecker;
	private final Clock clock;

	// 글이나 댓글을 신고한다. 대상의 처리 대기 신고가 3건이 되면 대상을 숨긴다
	// 판단 순서: 사유 OTHER인데 detail 없음(400) → 볼 수 없는 대상(404) → 내 글·댓글(400) → 이미 신고함(409)
	// 대상 행을 잠근 뒤 판단·저장·집계를 한다. 같은 대상의 신고가 차례로 처리되어,
	// 동시에 온 신고가 서로의 신고를 못 보고 숨김을 놓치거나(6.1) 같은 사람이 두 번 신고하는 것(6.2)을 막는다
	// design.md 3.2, 4.1, 4.2, 5.4, 6.1~6.3, D10, D11, Q17
	@Transactional
	public void report(Long userId, ReportCreateRequest request) {
		if (request.reason() == ReportReason.OTHER && (request.detail() == null || request.detail().isEmpty())) {
			throw new BusinessException(ErrorCode.COMMUNITY_REPORT_DETAIL_REQUIRED);
		}
		User user = getUser(userId);
		switch (request.targetType()) {
			case POST -> reportPost(user, request);
			case COMMENT -> reportComment(user, request);
		}
	}

	// 글 행을 잠그고 읽는다. 삭제됐거나, 읽을 수 없는 게시판이거나, 남의 숨긴 글이면 404 게시글 없음
	private void reportPost(User user, ReportCreateRequest request) {
		CommunityPost post = postRepository.findByIdForUpdate(request.targetId())
				.filter(p -> !p.isDeleted() && isVisible(p, user))
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMUNITY_POST_NOT_FOUND));
		if (saveAndCheckAutoHide(user, request, post.getAuthor().getId())) {
			post.hide(LocalDateTime.now(clock));
		}
	}

	// 댓글 행을 잠그고 읽는다. 댓글 → 글 → 게시판 순으로 따라간다 (6.3)
	// 댓글을 지웠거나 남의 숨긴 댓글(자리만 남은 댓글 포함)이면, 또는 글이 삭제됐거나 보이지 않으면 404 댓글 없음
	// 글 행은 잠그지 않는다. 글에는 쓰지 않으므로 글의 숨김·삭제를 덮어쓰지 않는다
	private void reportComment(User user, ReportCreateRequest request) {
		CommunityComment comment = commentRepository.findByIdForUpdate(request.targetId())
				.filter(c -> isShown(c, user.getId())
						&& !c.getPost().isDeleted()
						&& isVisible(c.getPost(), user))
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMUNITY_COMMENT_NOT_FOUND));
		if (saveAndCheckAutoHide(user, request, comment.getAuthor().getId())) {
			comment.hide(LocalDateTime.now(clock));
		}
	}

	// 자기 신고(400)와 중복 신고(409)를 막고 신고를 저장한다. 저장 뒤 대상의 처리 대기 신고가 3건 이상이면 true
	// 대상 행을 잠근 채로 불러야 한다. 집계 쿼리 전에 방금 저장한 신고가 DB에 들어가 있다 (IDENTITY라 save 때 INSERT)
	private boolean saveAndCheckAutoHide(User user, ReportCreateRequest request, Long targetAuthorId) {
		if (targetAuthorId.equals(user.getId())) {
			throw new BusinessException(ErrorCode.COMMUNITY_SELF_REPORT);
		}
		if (reportRepository.existsByReporterIdAndTargetTypeAndTargetId(user.getId(), request.targetType(), request.targetId())) {
			throw new BusinessException(ErrorCode.COMMUNITY_DUPLICATE_REPORT);
		}
		reportRepository.save(CommunityReport.create(user, request.targetType(), request.targetId(),
				request.reason(), request.detail()));
		// READ COMMITTED여야 맞다. 잠금을 기다리는 사이 앞사람이 커밋한 신고를 이 count가 봐야 3건째에 숨긴다.
		// 격리 수준을 REPEATABLE READ 이상으로 올리면 트랜잭션 시작 때의 스냅샷으로 세어 6.1의 경쟁이 다시 생긴다
		return reportRepository.countByTargetTypeAndTargetIdAndStatus(
				request.targetType(), request.targetId(), ReportStatus.PENDING) >= AUTO_HIDE_THRESHOLD;
	}

	// 이 사람에게 내용이 보이는 댓글인지. 지우지 않았고, 숨겼다면 작성자 본인일 때만 (CommunityCommentService와 같은 규칙)
	private boolean isShown(CommunityComment comment, Long viewerId) {
		return !comment.isDeleted() && (!comment.isHidden() || comment.getAuthor().getId().equals(viewerId));
	}

	// 이 사람에게 보이는 글인지. 읽을 수 있는 게시판이고, 숨겼다면 작성자 본인일 때만. 삭제 여부는 부르는 쪽이 본다
	// (CommunityCommentService와 같은 규칙)
	private boolean isVisible(CommunityPost post, User user) {
		return accessChecker.canRead(user, post.getBoard())
				&& (!post.isHidden() || post.getAuthor().getId().equals(user.getId()));
	}

	private User getUser(Long userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}
}
