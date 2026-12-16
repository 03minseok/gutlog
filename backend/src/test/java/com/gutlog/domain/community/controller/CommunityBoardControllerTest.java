package com.gutlog.domain.community.controller;

import com.gutlog.domain.guardian.link.entity.GuardianLink;
import com.gutlog.domain.guardian.link.repository.GuardianLinkRepository;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 게시판 목록 API 통합 테스트 (C03, design.md 3.1, 5.1, D2, Q6).
 * 회원가입·로그인은 실제 API로 하고, 관리자는 회원가입으로 만들 수 없어 DB에서 권한을 바꾼다.
 * 실제 요청 흐름과 같도록 @Transactional을 걸지 않고, 테스트가 끝날 때마다 데이터를 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CommunityBoardControllerTest {

	private static final String BOARDS = "/api/community/boards";

	@Autowired MockMvc mockMvc;
	@Autowired JdbcTemplate jdbc;
	@Autowired UserRepository userRepository;
	@Autowired GuardianLinkRepository linkRepository;

	@AfterEach
	void cleanUp() {
		linkRepository.deleteAllInBatch();
		userRepository.deleteAllInBatch();
	}

	@Test
	@DisplayName("환자 - 자유·환자·정보·질문 게시판이 보이고, 정보 게시판만 쓸 수 없다")
	void patient() throws Exception {
		String token = signupAndLogin("patient1", "PATIENT");

		expectBoards(getBoards(token),
				new String[]{"FREE", "PATIENT", "INFO", "QUESTION"},
				new Boolean[]{true, true, false, true});
	}

	@Test
	@DisplayName("보호자(환자와 연결 안 됨) - 자유·보호자·정보·질문 게시판이 보이고, 정보 게시판만 쓸 수 없다 (Q6)")
	void unlinkedGuardian() throws Exception {
		String token = signupAndLogin("guard1", "GUARDIAN");

		expectBoards(getBoards(token),
				new String[]{"FREE", "GUARDIAN", "INFO", "QUESTION"},
				new Boolean[]{true, true, false, true});
	}

	@Test
	@DisplayName("보호자(환자와 연결됨) - 연결 안 된 보호자와 같은 결과다 (Q6)")
	void linkedGuardian() throws Exception {
		signupAndLogin("patient1", "PATIENT");
		String token = signupAndLogin("guard1", "GUARDIAN");
		User patient = userRepository.findByUsername("patient1").orElseThrow();
		User guardian = userRepository.findByUsername("guard1").orElseThrow();
		linkRepository.save(GuardianLink.create(patient, guardian, LocalDateTime.of(2026, 12, 15, 12, 0)));

		expectBoards(getBoards(token),
				new String[]{"FREE", "GUARDIAN", "INFO", "QUESTION"},
				new Boolean[]{true, true, false, true});
	}

	@Test
	@DisplayName("기타 - 자유·정보·질문 게시판만 보이고, 정보 게시판은 쓸 수 없다 (Q1)")
	void other() throws Exception {
		String token = signupAndLogin("other1", "OTHER");

		expectBoards(getBoards(token),
				new String[]{"FREE", "INFO", "QUESTION"},
				new Boolean[]{true, false, true});
	}

	@ParameterizedTest(name = "역할 {0}인 관리자")
	@ValueSource(strings = {"PATIENT", "GUARDIAN", "OTHER"})
	@DisplayName("관리자 - 역할과 관계없이 게시판 5개가 모두 보이고 모두 쓸 수 있다 (D1)")
	void admin(String role) throws Exception {
		signup("admin1", role);
		jdbc.update("update users set authority = 'ADMIN' where username = ?", "admin1");
		String token = login("admin1");

		expectBoards(getBoards(token),
				new String[]{"FREE", "PATIENT", "GUARDIAN", "INFO", "QUESTION"},
				new Boolean[]{true, true, true, true, true});
	}

	@Test
	@DisplayName("DB 기준 - 로그인 뒤 관리자로 바뀌면 같은 토큰으로도 바로 관리자 결과가 나온다 (D2)")
	void promotedAfterLogin() throws Exception {
		String token = signupAndLogin("patient1", "PATIENT");

		jdbc.update("update users set authority = 'ADMIN' where username = ?", "patient1");

		expectBoards(getBoards(token),
				new String[]{"FREE", "PATIENT", "GUARDIAN", "INFO", "QUESTION"},
				new Boolean[]{true, true, true, true, true});
	}

	@Test
	@DisplayName("DB 기준 - 관리자 토큰이어도 DB에서 일반 사용자로 바뀌면 역할 결과가 나온다 (D2)")
	void demotedAfterLogin() throws Exception {
		signup("admin1", "GUARDIAN");
		jdbc.update("update users set authority = 'ADMIN' where username = ?", "admin1");
		String token = login("admin1");

		jdbc.update("update users set authority = 'USER' where username = ?", "admin1");

		expectBoards(getBoards(token),
				new String[]{"FREE", "GUARDIAN", "INFO", "QUESTION"},
				new Boolean[]{true, true, false, true});
	}

	@Test
	@DisplayName("토큰이 없으면 401이다")
	void noToken() throws Exception {
		mockMvc.perform(get(BOARDS))
				.andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("토큰의 사용자가 DB에 없으면 404 USER_NOT_FOUND다")
	void userGone() throws Exception {
		String token = signupAndLogin("patient1", "PATIENT");
		userRepository.deleteAllInBatch();

		getBoards(token)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.data").value(nullValue()))
				.andExpect(jsonPath("$.message").value("사용자를 찾을 수 없습니다."));
	}

	private ResultActions getBoards(String token) throws Exception {
		return mockMvc.perform(get(BOARDS).header("Authorization", token));
	}

	/** 목록이 이 순서·이 개수 그대로이고, 응답 한 줄에는 board와 canWrite만 있다 */
	private void expectBoards(ResultActions result, String[] boards, Boolean[] canWrite) throws Exception {
		result.andExpect(status().isOk())
				.andExpect(jsonPath("$.success").value(true))
				.andExpect(jsonPath("$.message").value(nullValue()))
				.andExpect(jsonPath("$.data[*].board", contains(boards)))
				.andExpect(jsonPath("$.data[*].canWrite", contains(canWrite)))
				.andExpect(jsonPath("$.data[0].*", hasSize(2)));
	}

	private String signupAndLogin(String username, String role) throws Exception {
		signup(username, role);
		return login(username);
	}

	private void signup(String username, String role) throws Exception {
		String ibdType = role.equals("PATIENT") ? ", \"ibdType\": \"CROHNS_DISEASE\"" : "";
		mockMvc.perform(post("/api/users/signup").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123", "nickname": "%s", "role": "%s"%s}
						""".formatted(username, username, role, ibdType)))
				.andExpect(status().isOk());
	}

	private String login(String username) throws Exception {
		String body = mockMvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123"}
						""".formatted(username)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return "Bearer " + JsonPath.read(body, "$.data.accessToken");
	}
}
