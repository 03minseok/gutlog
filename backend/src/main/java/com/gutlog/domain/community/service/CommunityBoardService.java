package com.gutlog.domain.community.service;

import com.gutlog.domain.community.dto.response.BoardResponse;
import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.gutlog.global.exception.BusinessException;
import com.gutlog.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommunityBoardService {
	private final UserRepository userRepository;
	private final CommunityAccessChecker accessChecker;

	// 내가 읽을 수 있는 게시판만 BoardType 선언 순서(FREE, PATIENT, GUARDIAN, INFO, QUESTION)로 돌려준다
	// 역할·관리자 여부는 DB의 사용자 행으로 판단한다
	// design.md 3.1, 5.1, D2
	public List<BoardResponse> getBoards(Long userId) {
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		return Arrays.stream(BoardType.values())
				.filter(board -> accessChecker.canRead(user, board))
				.map(board -> new BoardResponse(board, accessChecker.canWrite(user, board)))
				.toList();
	}
}
