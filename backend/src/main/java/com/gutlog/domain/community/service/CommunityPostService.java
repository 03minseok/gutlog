package com.gutlog.domain.community.service;

import com.gutlog.domain.community.dto.request.PostCreateRequest;
import com.gutlog.domain.community.dto.request.PostUpdateRequest;
import com.gutlog.domain.community.dto.response.PostDetailResponse;
import com.gutlog.domain.community.dto.response.PostListResponse;
import com.gutlog.domain.community.dto.response.PostSummaryResponse;
import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.community.entity.CommunityPost;
import com.gutlog.domain.community.repository.CommunityCommentRepository;
import com.gutlog.domain.community.repository.CommunityPostRepository;
import com.gutlog.domain.community.repository.PostCommentCount;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.exception.BusinessException;
import com.gutlog.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 커뮤니티 글 목록·작성·상세·수정·삭제. (design.md 4.1, 5.2)
 * 게시판 권한은 CommunityAccessChecker만으로 판단하고, 거부는 모두 404다 (3.1, Q4).
 * 역할·관리자 여부는 요청마다 DB의 사용자 행으로 판단한다 (D2).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommunityPostService {
	private final CommunityPostRepository postRepository;
	private final CommunityCommentRepository commentRepository;
	private final UserRepository userRepository;
	private final CommunityAccessChecker accessChecker;
	private final Clock clock;

	// 글쓰기 권한이 있는 게시판에 글을 쓴다. 권한이 없으면(정보 게시판의 일반 사용자 포함) 404 게시판 없음
	// design.md 3.1, 5.2, Q3, Q4
	@Transactional
	public PostDetailResponse createPost(Long userId, PostCreateRequest request) {
		User user = getUser(userId);
		if (!accessChecker.canWrite(user, request.board())) {
			throw new BusinessException(ErrorCode.COMMUNITY_BOARD_NOT_FOUND);
		}
		CommunityPost post = postRepository.save(
				CommunityPost.create(request.board(), user, request.title(), request.content()));
		return PostDetailResponse.of(post, userId);
	}

	// 게시판의 글 목록을 최신순으로 size개 준다. 읽을 수 없는 게시판이면 404 게시판 없음
	// 삭제한 글은 빠지고, 숨긴 글은 내 글일 때만 hidden: true로 나온다. 다음 페이지가 없으면 nextCursor는 null이다
	// 댓글 수는 이번 페이지 글 id로 한 번에 센다. 페이지 크기와 관계없이 쿼리는 사용자·글·댓글 수 세 번이다
	// design.md 3.1, 4.1, 5.2, 6.4, 6.5, D6, Q12
	public PostListResponse getPosts(Long userId, BoardType board, Long cursor, int size) {
		User user = getUser(userId);
		if (!accessChecker.canRead(user, board)) {
			throw new BusinessException(ErrorCode.COMMUNITY_BOARD_NOT_FOUND);
		}
		List<CommunityPost> rows = postRepository.findPage(
				board, userId, cursor == null ? Long.MAX_VALUE : cursor, PageRequest.of(0, size + 1));
		boolean hasNext = rows.size() > size;
		List<CommunityPost> page = hasNext ? rows.subList(0, size) : rows;

		Map<Long, Long> commentCounts = countVisibleComments(page);
		List<PostSummaryResponse> posts = page.stream()
				.map(post -> PostSummaryResponse.of(post, userId, commentCounts.getOrDefault(post.getId(), 0L)))
				.toList();
		Long nextCursor = hasNext ? page.getLast().getId() : null;
		return new PostListResponse(posts, nextCursor);
	}

	// 글 상세. 삭제된 글, 읽을 수 없는 게시판의 글, 남의 숨긴 글(관리자 포함)은 404다. 내 숨긴 글은 hidden: true로 보인다
	// design.md 4.1, 6.3, 6.7
	public PostDetailResponse getPost(Long userId, Long postId) {
		User user = getUser(userId);
		CommunityPost post = postRepository.findByIdAndDeletedAtIsNull(postId)
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMUNITY_POST_NOT_FOUND));
		if (!accessChecker.canRead(user, post.getBoard()) || (post.isHidden() && !isAuthor(post, userId))) {
			throw new BusinessException(ErrorCode.COMMUNITY_POST_NOT_FOUND);
		}
		return PostDetailResponse.of(post, userId);
	}

	// 내 글의 제목과 본문을 전체 교체한다. 게시판은 바뀌지 않는다. 숨겨진 내 글은 400이다
	// 행을 잠근 뒤 숨김·삭제 여부를 판단해, 수정 중에 커밋된 숨김·삭제를 덮어쓰지 않는다
	// design.md 3.2, 4.1, 5.2, 6.1, D7, D8, Q10
	@Transactional
	public PostDetailResponse updatePost(Long userId, Long postId, PostUpdateRequest request) {
		User user = getUser(userId);
		CommunityPost post = getOwnPostForUpdate(user, postId);
		if (post.isHidden()) {
			throw new BusinessException(ErrorCode.COMMUNITY_HIDDEN_CONTENT);
		}
		post.edit(request.title(), request.content(), LocalDateTime.now(clock));
		return PostDetailResponse.of(post, userId);
	}

	// 내 글에 삭제 표시를 남긴다. 숨겨진 내 글도 지울 수 있다. 행은 지우지 않는다
	// design.md 3.2, 4.1, 6.1, D8, Q11
	@Transactional
	public void deletePost(Long userId, Long postId) {
		User user = getUser(userId);
		CommunityPost post = getOwnPostForUpdate(user, postId);
		post.delete(LocalDateTime.now(clock));
	}

	// 글 행을 잠그고 읽은 뒤, 삭제됐거나 읽을 수 없는 게시판이거나 작성자가 아니면(관리자 포함) 404를 던진다
	// 남의 숨긴 글도 작성자 확인에서 404가 된다
	private CommunityPost getOwnPostForUpdate(User user, Long postId) {
		CommunityPost post = postRepository.findByIdForUpdate(postId)
				.orElseThrow(() -> new BusinessException(ErrorCode.COMMUNITY_POST_NOT_FOUND));
		if (post.isDeleted()
				|| !accessChecker.canRead(user, post.getBoard())
				|| !isAuthor(post, user.getId())) {
			throw new BusinessException(ErrorCode.COMMUNITY_POST_NOT_FOUND);
		}
		return post;
	}

	// 글 id별 보이는 댓글 수. 글이 없으면 쿼리를 보내지 않는다 (빈 IN 목록 방지)
	private Map<Long, Long> countVisibleComments(List<CommunityPost> posts) {
		if (posts.isEmpty()) {
			return Map.of();
		}
		List<Long> postIds = posts.stream().map(CommunityPost::getId).toList();
		return commentRepository.countVisibleByPostIds(postIds).stream()
				.collect(Collectors.toMap(PostCommentCount::postId, PostCommentCount::count));
	}

	private boolean isAuthor(CommunityPost post, Long userId) {
		return post.getAuthor().getId().equals(userId);
	}

	private User getUser(Long userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}
}
