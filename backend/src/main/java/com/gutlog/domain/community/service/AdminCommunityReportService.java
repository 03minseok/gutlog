package com.gutlog.domain.community.service;

import com.gutlog.domain.community.dto.request.AdminReportView;
import com.gutlog.domain.community.dto.response.AdminReportTargetResponse;
import com.gutlog.domain.community.dto.response.AuthorResponse;
import com.gutlog.domain.community.entity.CommunityComment;
import com.gutlog.domain.community.entity.CommunityPost;
import com.gutlog.domain.community.entity.CommunityReport;
import com.gutlog.domain.community.entity.ReportReason;
import com.gutlog.domain.community.entity.ReportStatus;
import com.gutlog.domain.community.entity.ReportTarget;
import com.gutlog.domain.community.entity.ReportTargetType;
import com.gutlog.domain.community.repository.CommunityCommentRepository;
import com.gutlog.domain.community.repository.CommunityPostRepository;
import com.gutlog.domain.community.repository.CommunityReportRepository;
import com.gutlog.domain.community.repository.ReportOtherDetail;
import com.gutlog.domain.community.repository.ReportReasonCount;
import com.gutlog.domain.user.entity.Authority;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.exception.BusinessException;
import com.gutlog.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 관리자 신고 목록과 처리(숨김 확정·기각·되살리기). (design.md 5.5, 6.1, D10, Q19)
 * Security가 토큰의 ADMIN 권한으로 거른 뒤, 여기서 DB의 users.authority를 한 번 더 확인한다 (D2, 2026-12-17 개발자 결정).
 * 처리는 신고 접수와 같은 대상 행을 잠가, 자동 숨김과 관리자 처리가 엇갈리지 않게 한다 (6.1).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminCommunityReportService {
	/** 기각되지 않은 신고. 목록 집계와 되살리기가 다루는 범위다 */
	private static final List<ReportStatus> OPEN = List.of(ReportStatus.PENDING, ReportStatus.ACCEPTED);

	private final CommunityReportRepository reportRepository;
	private final CommunityPostRepository postRepository;
	private final CommunityCommentRepository commentRepository;
	private final UserRepository userRepository;
	private final Clock clock;

	// 신고된 대상 목록. 기각되지 않은 신고를 대상별로 묶고, PENDING은 처리 대기 신고가 있는 대상, HIDDEN은 지금 숨겨진 대상만 남긴다
	// 마지막 신고가 최근인 대상부터 준다. 신고는 있는데 대상 행이 없으면 뺀다
	// 대상 수와 관계없이 쿼리는 사용자 1 + 신고 집계 1 + 기타 상세 1 + 글 1 + 댓글 1번이다 (대상이 없는 종류는 부르지 않는다)
	public List<AdminReportTargetResponse> getTargets(Long userId, AdminReportView view) {
		getAdmin(userId);
		// pending, accepted인 신고 불러오기 -> 신고 대상(유형, id) 별로 유형별 신고당한 횟수, 관련 정보 불러오기
		Map<TargetKey, Summary> summaries = summarize(reportRepository.countOpenByTargetAndReason(OPEN));
		if (summaries.isEmpty()) {
			return List.of();
		}
		for (ReportOtherDetail detail : reportRepository.findOpenOtherDetails(OPEN)) {
			Summary summary = summaries.get(new TargetKey(detail.targetType(), detail.targetId()));
			if (summary != null) {
				summary.otherDetails.add(detail.detail());
			}
		}
		// pending, accepted인 신고 대상 글, 댓글 로 분류
		Map<Long, CommunityPost> posts = loadPosts(summaries.keySet());
		Map<Long, CommunityComment> comments = loadComments(summaries.keySet());

		return summaries.entrySet().stream()
				.sorted(Comparator.comparing(
						(Map.Entry<TargetKey, Summary> e) -> e.getValue().lastReportedAt // 1순위 정렬식, Map.Entry로 e 타입 명시
						)
						.thenComparing(e -> e.getValue().lastReportId) // 2순위 정렬식
						.reversed())
				//응답 dto로 변환
				.map(e -> toResponse(e.getKey(), e.getValue(), posts, comments))
				// = .filter(Optional::isPresent).map(Optional::get) = 빈 Optional 제거
				.flatMap(Optional::stream)
				.filter(row -> switch (view) {
					case PENDING -> row.pendingCount() > 0;
					case HIDDEN -> row.hidden();
				})
				.toList();
	}

	// 숨김 확정. 대상을 숨기고(이미 숨겨져 있으면 그대로) 처리 대기 신고를 ACCEPTED로 바꾼다
	// 대상 행이 없거나 처리 대기 신고가 없으면 404
	@Transactional
	public void hide(Long userId, ReportTargetType targetType, Long targetId) {
		User admin = getAdmin(userId);
		ReportTarget target = lockTarget(targetType, targetId);
		List<CommunityReport> pending = reports(targetType, targetId, List.of(ReportStatus.PENDING));
		LocalDateTime now = LocalDateTime.now(clock);
		target.hide(now);
		pending.forEach(report -> report.accept(admin, now));
	}

	// 기각. 숨김을 풀고 처리 대기 신고를 DISMISSED로 바꾼다. 대기 신고가 0건이 되어 새로 3건이 쌓여야 다시 숨겨진다 (D10)
	// 대상 행이 없거나 처리 대기 신고가 없으면 404
	@Transactional
	public void dismiss(Long userId, ReportTargetType targetType, Long targetId) {
		User admin = getAdmin(userId);
		ReportTarget target = lockTarget(targetType, targetId);
		List<CommunityReport> pending = reports(targetType, targetId, List.of(ReportStatus.PENDING));
		LocalDateTime now = LocalDateTime.now(clock);
		target.unhide();
		pending.forEach(report -> report.dismiss(admin, now));
	}

	// 되살리기. 숨김을 풀고 기각되지 않은 신고(ACCEPTED와, 자동 숨김 뒤 처리 전인 PENDING)를 DISMISSED로 바꾼다
	// PENDING도 바꿔야 대기 신고가 0건이 되어, 다음 신고 1건으로 바로 다시 숨겨지지 않는다 (D10, 2026-12-17 개발자 결정)
	// 대상 행이 없거나 숨겨지지 않은 대상이면 404
	@Transactional
	public void restore(Long userId, ReportTargetType targetType, Long targetId) {
		User admin = getAdmin(userId);
		ReportTarget target = lockTarget(targetType, targetId);
		if (!target.isHidden()) {
			throw new BusinessException(ErrorCode.REPORT_TARGET_NOT_FOUND);
		}
		LocalDateTime now = LocalDateTime.now(clock);
		target.unhide();
		reportRepository.findAllByTargetTypeAndTargetIdAndStatusIn(targetType, targetId, OPEN)
				.forEach(report -> report.dismiss(admin, now));
	}

	// 대상 행을 SELECT ... FOR UPDATE로 잠그고 읽는다. 신고 접수(자동 숨김)와 같은 행을 잠가 차례로 처리된다 (6.1)
	// 잠그기 전에 이 트랜잭션에서 대상을 읽지 않는다 (먼저 읽으면 잠근 뒤에도 예전 값을 쓴다)
	// 작성자가 지운 대상도 처리할 수 있다 (5.5)
	private ReportTarget lockTarget(ReportTargetType targetType, Long targetId) {
		Optional<? extends ReportTarget> target = switch (targetType) {
			case POST -> postRepository.findByIdForUpdate(targetId);
			case COMMENT -> commentRepository.findByIdForUpdate(targetId);
		};
		return target.orElseThrow(() -> new BusinessException(ErrorCode.REPORT_TARGET_NOT_FOUND));
	}

	// 대상의 신고 중 statuses인 것. 하나도 없으면 처리할 신고가 없으므로 404
	private List<CommunityReport> reports(ReportTargetType targetType, Long targetId, List<ReportStatus> statuses) {
		List<CommunityReport> reports = reportRepository.findAllByTargetTypeAndTargetIdAndStatusIn(targetType, targetId, statuses);
		if (reports.isEmpty()) {
			throw new BusinessException(ErrorCode.REPORT_TARGET_NOT_FOUND);
		}
		return reports;
	}

	/** 대상 하나의 신고 집계. reasonCounts는 사유 5개를 0건으로 채워 두고 시작한다 */
	private static final class Summary {
		private final Map<ReportReason, Long> reasonCounts = new EnumMap<>(ReportReason.class);
		private final List<String> otherDetails = new ArrayList<>();
		private long pendingCount;
		private Long lastReportId;
		private LocalDateTime lastReportedAt;

		private Summary() {
			for (ReportReason reason : ReportReason.values()) {
				reasonCounts.put(reason, 0L);
			}
		}
	}

	// 대상·사유별 집계를 대상별로 묶는다
	private Map<TargetKey, Summary> summarize(List<ReportReasonCount> counts) {
		Map<TargetKey, Summary> summaries = new LinkedHashMap<>();
		for (ReportReasonCount count : counts) {
			// 같은 대상(TargetKey)이면 기존 값(Summary)을 꺼내오고, 없으면 새로 만들어서 맵에 넣은 뒤 반환
			Summary summary = summaries.computeIfAbsent(new TargetKey(count.targetType(), count.targetId()), k -> new Summary());
			summary.reasonCounts.put(count.reason(), count.count());
			summary.pendingCount += count.pendingCount();
			if (summary.lastReportId == null || count.lastReportId() > summary.lastReportId) {
				summary.lastReportId = count.lastReportId();
			}
			if (summary.lastReportedAt == null || count.lastReportedAt().isAfter(summary.lastReportedAt)) {
				summary.lastReportedAt = count.lastReportedAt();
			}
		}
		return summaries;
	}

	private Map<Long, CommunityPost> loadPosts(Set<TargetKey> keys) {
		List<Long> ids = idsOf(keys, ReportTargetType.POST);
		if (ids.isEmpty()) {
			return Map.of();
		}
		return postRepository.findAllWithAuthorByIdIn(ids).stream()
				.collect(Collectors.toMap(CommunityPost::getId, Function.identity()));
	}

	private Map<Long, CommunityComment> loadComments(Set<TargetKey> keys) {
		List<Long> ids = idsOf(keys, ReportTargetType.COMMENT);
		if (ids.isEmpty()) {
			return Map.of();
		}
		return commentRepository.findAllWithAuthorAndPostByIdIn(ids).stream()
				.collect(Collectors.toMap(CommunityComment::getId, Function.identity()));
	}

	private List<Long> idsOf(Set<TargetKey> keys, ReportTargetType type) {
		return keys.stream().filter(k -> k.type() == type).map(TargetKey::id).toList();
	}

	// 목록 한 줄을 만든다. 대상 행이 없으면 비어 있다
	private Optional<AdminReportTargetResponse> toResponse(TargetKey key, Summary summary,
			Map<Long, CommunityPost> posts, Map<Long, CommunityComment> comments) {
		return switch (key.type()) {
			case POST -> Optional.ofNullable(posts.get(key.id())).map(post -> new AdminReportTargetResponse(
					key.type(), key.id(), post.getId(), post.getBoard(), post.getTitle(), post.getContent(),
					AuthorResponse.from(post.getAuthor()), post.isHidden(), post.isDeleted(),
					summary.pendingCount, summary.reasonCounts, summary.otherDetails, summary.lastReportedAt));
			case COMMENT -> Optional.ofNullable(comments.get(key.id())).map(comment -> new AdminReportTargetResponse(
					key.type(), key.id(), comment.getPost().getId(), comment.getPost().getBoard(), null, comment.getContent(),
					AuthorResponse.from(comment.getAuthor()), comment.isHidden(), comment.isDeleted(),
					summary.pendingCount, summary.reasonCounts, summary.otherDetails, summary.lastReportedAt));
		};
	}

	// DB의 사용자 행으로 관리자인지 확인한다. 토큰을 받은 뒤 관리자에서 내려갔으면 403
	private User getAdmin(Long userId) {
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		if (user.getAuthority() != Authority.ADMIN) {
			throw new BusinessException(ErrorCode.COMMUNITY_ADMIN_REQUIRED);
		}
		return user;
	}

	private record TargetKey(ReportTargetType type, Long id) {
	}


}
