package com.gutlog.domain.community.dto.request;

import java.util.regex.Pattern;

/**
 * 커뮤니티 제목·본문·댓글의 앞뒤 공백을 지운다. (design.md 5.2, D3)
 * String.strip()이 지우는 공백에 더해, 화면에 보이지 않는 문자도 앞뒤에서 지운다.
 * 그래서 이런 문자로만 된 값은 빈 문자열이 되어 @NotBlank에서 400이 된다. (2026-12-16 개발자 결정)
 * - 유니코드 공백(Z): 줄바꿈 없는 공백(U+00A0) 등
 * - 서식 문자(Cf): 폭 없는 공백(U+200B), BOM(U+FEFF) 등
 * - 한글 채움 문자(U+115F, U+1160, U+3164, U+FFA0), 점자 빈칸(U+2800)
 * 가운데에 있는 문자는 그대로 둔다.
 */
final class CommunityText {
	private static final String INVISIBLE = "[\\p{javaWhitespace}\\p{Z}\\p{Cf}\\u115F\\u1160\\u3164\\uFFA0\\u2800]+";
	private static final Pattern EDGES = Pattern.compile("^" + INVISIBLE + "|" + INVISIBLE + "$");

	private CommunityText() {
	}

	static String strip(String value) {
		return value == null ? null : EDGES.matcher(value).replaceAll("");
	}
}
