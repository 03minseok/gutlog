package com.gutlog.domain.community.dto.response;

import com.gutlog.domain.user.entity.Authority;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;

/**
 * 글·댓글 작성자 표시. 닉네임·역할·관리자 여부만 담는다.
 * 질환 종류(ibdType)와 사용자 id는 넣지 않는다. (design.md 4.3, Q8)
 */
public record AuthorResponse(
		String nickname,
		Role role,
		boolean admin
) {
	public static AuthorResponse from(User user) {
		return new AuthorResponse(user.getNickname(), user.getRole(), user.getAuthority() == Authority.ADMIN);
	}
}
