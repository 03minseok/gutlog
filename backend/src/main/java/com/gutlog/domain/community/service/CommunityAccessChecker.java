package com.gutlog.domain.community.service;

import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.user.entity.Authority;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import org.springframework.stereotype.Service;

/**
 * 게시판 × 역할 권한을 판단하는 유일한 곳. 커뮤니티 서비스는 각자 판단하지 않고 이것만 부른다. (design.md 3.1)
 * 역할과 관리자 여부는 토큰이 아니라 DB의 users 행으로 판단한다 (D2). 부르는 서비스가 userRepository로 읽은 User를 넘긴다.
 * 관리자이면 역할과 관계없이 모든 게시판을 읽고 쓴다 (D1).
 * 거부를 예외가 아니라 false로 돌려준다. 거부는 모두 404지만 문구는 부르는 곳(게시판 없음·글 없음)마다 달라서다 (Q4).
 */
@Service
public class CommunityAccessChecker {

	// 이 사용자가 이 게시판의 글을 읽을 수 있는지. 읽을 수 있으면 댓글도 쓸 수 있다 (Q15)
	// design.md 3.1, Q1, Q2, Q6, Q7
	public boolean canRead(User user, BoardType board) {
		if (isAdmin(user)) {
			return true;
		}
		return switch (board) {
			case FREE, INFO, QUESTION -> true;
			case PATIENT -> user.getRole() == Role.PATIENT;
			case GUARDIAN -> user.getRole() == Role.GUARDIAN;
		};
	}

	// 이 사용자가 이 게시판에 글을 쓸 수 있는지. 읽을 수 없는 게시판에는 쓸 수 없고, 정보 게시판은 관리자만 쓴다
	// design.md 3.1, Q3, D1
	public boolean canWrite(User user, BoardType board) {
		if (!canRead(user, board)) {
			return false;
		}
		return board != BoardType.INFO || isAdmin(user);
	}

	private boolean isAdmin(User user) {
		return user.getAuthority() == Authority.ADMIN;
	}
}
