package com.gutlog.domain.community.dto.response;

import com.gutlog.domain.community.entity.BoardType;

/**
 * 내가 읽을 수 있는 게시판 한 줄과 글쓰기 가능 여부. (design.md 5.1)
 */
public record BoardResponse(
		BoardType board,
		boolean canWrite
) {
}
