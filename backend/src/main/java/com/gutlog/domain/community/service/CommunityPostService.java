package com.gutlog.domain.community.service;

import com.gutlog.domain.community.dto.request.PostCreateRequest;
import com.gutlog.domain.community.dto.request.PostUpdateRequest;
import com.gutlog.domain.community.dto.response.PostDetailResponse;
import com.gutlog.domain.community.entity.CommunityPost;
import com.gutlog.domain.community.repository.CommunityPostRepository;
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
 * 커뮤니티 글 작성·상세·수정·삭제. (design.md 4.1, 5.2)
 * 게시판 권한은 CommunityAccessChecker만으로 판단하고, 거부는 모두 404다 (3.1, Q4).
 * 역할·관리자 여부는 요청마다 DB의 사용자 행으로 판단한다 (D2).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommunityPostService {
	private final CommunityPostRepository postRepository;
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

	private boolean isAuthor(CommunityPost post, Long userId) {
		return post.getAuthor().getId().equals(userId);
	}

	private User getUser(Long userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}
}
