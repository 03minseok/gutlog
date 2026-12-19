package com.gutlog.domain.community.support;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 커뮤니티 통합 테스트의 공통 도우미. 실제 API로 가입·로그인·글·댓글·신고·관리자 처리를 하고, API로 만들 수 없는 상태(관리자 권한, 숨김)는 DB로 바꾼다.
 * 스프링 빈이 아니다. 테스트가 MockMvc와 JdbcTemplate을 넘겨 직접 만든다 (테스트 소스의 @Component는 모든 테스트 컨텍스트에 등록되므로).
 * 요청 메서드는 결과를 검사하지 않고 ResultActions를 돌려준다. 검사는 부르는 테스트가 한다. 이름이 ~Id로 끝나는 메서드만 200을 확인하고 id를 돌려준다.
 * 문자열 인자(제목·본문·댓글·신고 상세)는 JSON 문자열 안에 그대로 들어간다. 따옴표는 쓰지 않고, \t·\n·\\u는 이스케이프한 채로 넘긴다.
 */
public class CommunityTestApi {

	public static final String BOARDS = "/api/community/boards";
	public static final String POSTS = "/api/community/posts";
	public static final String COMMENTS = "/api/community/comments";
	public static final String REPORTS = "/api/community/reports";
	public static final String ADMIN_REPORTS = "/api/admin/community/reports";

	private final MockMvc mockMvc;
	private final JdbcTemplate jdbc;

	public CommunityTestApi(MockMvc mockMvc, JdbcTemplate jdbc) {
		this.mockMvc = mockMvc;
		this.jdbc = jdbc;
	}

	// ---- 계정 ----

	/** 가입하고 로그인해 "Bearer ..." 토큰을 돌려준다. 환자면 질환 종류를 함께 보낸다 */
	public String signupAndLogin(String username, String nickname, String role) throws Exception {
		signup(username, nickname, role);
		return login(username);
	}

	/** 닉네임을 아이디와 같게 해서 가입하고 로그인한다. 아이디는 닉네임 제한(8자) 안이어야 한다 */
	public String signupAndLogin(String username, String role) throws Exception {
		return signupAndLogin(username, username, role);
	}

	public void signup(String username, String nickname, String role) throws Exception {
		String ibdType = role.equals("PATIENT") ? ", \"ibdType\": \"CROHNS_DISEASE\"" : "";
		mockMvc.perform(post("/api/users/signup").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123", "nickname": "%s", "role": "%s"%s}
						""".formatted(username, nickname, role, ibdType)))
				.andExpect(status().isOk());
	}

	/** 가입한 뒤 DB에서 관리자로 바꾸고 로그인한다. 토큰에 ADMIN 권한이 들어가도록 바꾼 다음에 로그인한다 */
	public String signupAdminAndLogin(String username, String nickname, String role) throws Exception {
		signup(username, nickname, role);
		setAuthority(username, "ADMIN");
		return login(username);
	}

	/** 환자로 가입한 관리자. 닉네임은 아이디와 같다 */
	public String signupAdminAndLogin(String username) throws Exception {
		return signupAdminAndLogin(username, username, "PATIENT");
	}

	public String login(String username) throws Exception {
		String body = mockMvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123"}
						""".formatted(username)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return "Bearer " + JsonPath.read(body, "$.data.accessToken");
	}

	// ---- 게시판·글 ----

	public ResultActions boards(String token) throws Exception {
		return perform(get(BOARDS), token);
	}

	public ResultActions posts(String token, String board) throws Exception {
		return perform(get(POSTS).param("board", board), token);
	}

	public ResultActions postDetail(String token, Long postId) throws Exception {
		return perform(get(POSTS + "/" + postId), token);
	}

	/** 제목 "제목", 본문 "본문"으로 글을 쓴다 */
	public ResultActions createPost(String token, String board) throws Exception {
		return createPost(token, board, "제목", "본문");
	}

	public ResultActions createPost(String token, String board, String title, String content) throws Exception {
		return send(post(POSTS), token, """
				{"board": "%s", "title": "%s", "content": "%s"}
				""".formatted(board, title, content));
	}

	/** 제목 "제목", 본문 "본문"으로 글을 쓰고 id를 돌려준다 */
	public Long postId(String token, String board) throws Exception {
		return idOf(createPost(token, board));
	}

	/** 제목 "고친 제목", 본문 "고친 본문"으로 고친다 */
	public ResultActions updatePost(String token, Long postId) throws Exception {
		return updatePost(token, postId, "고친 제목", "고친 본문");
	}

	public ResultActions updatePost(String token, Long postId, String title, String content) throws Exception {
		return send(put(POSTS + "/" + postId), token, """
				{"title": "%s", "content": "%s"}
				""".formatted(title, content));
	}

	public ResultActions deletePost(String token, Long postId) throws Exception {
		return perform(delete(POSTS + "/" + postId), token);
	}

	// ---- 댓글 ----

	public ResultActions comments(String token, Long postId) throws Exception {
		return perform(get(POSTS + "/" + postId + "/comments"), token);
	}

	/** 내용 "댓글"로 단다. parentId가 null이면 최상위 댓글, 아니면 그 댓글의 답글이다 */
	public ResultActions createComment(String token, Long postId, Long parentId) throws Exception {
		return createComment(token, postId, parentId, "댓글");
	}

	/** parentId가 null이면 최상위 댓글, 아니면 그 댓글의 답글을 단다 */
	public ResultActions createComment(String token, Long postId, Long parentId, String content) throws Exception {
		String parent = parentId == null ? "" : ", \"parentId\": " + parentId;
		return send(post(POSTS + "/" + postId + "/comments"), token, """
				{"content": "%s"%s}
				""".formatted(content, parent));
	}

	/** 내용 "댓글"로 최상위 댓글을 달고 id를 돌려준다 */
	public Long commentId(String token, Long postId) throws Exception {
		return idOf(createComment(token, postId, null));
	}

	public Long commentId(String token, Long postId, String content) throws Exception {
		return idOf(createComment(token, postId, null, content));
	}

	/** 내용 "답글"로 답글을 달고 id를 돌려준다 */
	public Long replyId(String token, Long postId, Long parentId) throws Exception {
		return idOf(createComment(token, postId, parentId, "답글"));
	}

	public Long replyId(String token, Long postId, Long parentId, String content) throws Exception {
		return idOf(createComment(token, postId, parentId, content));
	}

	/** 내용 "고친 댓글"로 고친다 */
	public ResultActions updateComment(String token, Long commentId) throws Exception {
		return updateComment(token, commentId, "고친 댓글");
	}

	public ResultActions updateComment(String token, Long commentId, String content) throws Exception {
		return send(put(COMMENTS + "/" + commentId), token, """
				{"content": "%s"}
				""".formatted(content));
	}

	public ResultActions deleteComment(String token, Long commentId) throws Exception {
		return perform(delete(COMMENTS + "/" + commentId), token);
	}

	// ---- 신고·관리자 ----

	/** type은 POST 또는 COMMENT. 사유는 SPAM이다 */
	public ResultActions report(String token, String type, Long targetId) throws Exception {
		return report(token, type, targetId, "SPAM");
	}

	/** detail을 보내지 않는다 */
	public ResultActions report(String token, String type, Long targetId, String reason) throws Exception {
		return reportJson(token, """
				{"targetType": "%s", "targetId": %d, "reason": "%s"}
				""".formatted(type, targetId, reason));
	}

	public ResultActions report(String token, String type, Long targetId, String reason, String detail) throws Exception {
		return reportJson(token, """
				{"targetType": "%s", "targetId": %d, "reason": "%s", "detail": "%s"}
				""".formatted(type, targetId, reason, detail));
	}

	/** 신고 본문을 그대로 보낸다. 형식이 틀린 요청을 확인할 때 쓴다 */
	public ResultActions reportJson(String token, String json) throws Exception {
		return send(post(REPORTS), token, json);
	}

	/** status는 PENDING 또는 HIDDEN */
	public ResultActions adminReports(String token, String status) throws Exception {
		return perform(get(ADMIN_REPORTS).param("status", status), token);
	}

	/** action은 hide, dismiss, restore */
	public ResultActions adminProcess(String token, String action, String type, Long targetId) throws Exception {
		return perform(patch(ADMIN_REPORTS + "/" + type + "/" + targetId + "/" + action), token);
	}

	/** JSON 본문을 그대로 보낸다. 형식이 틀린 요청처럼 위 메서드로 만들 수 없는 요청에 쓴다. token이 null이면 헤더 없이 보낸다 */
	public ResultActions send(MockHttpServletRequestBuilder request, String token, String json) throws Exception {
		return perform(request.contentType(MediaType.APPLICATION_JSON).content(json), token);
	}

	// ---- 응답 ----

	/** 200인지 확인하고 data.id를 돌려준다 */
	public Long idOf(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	public static String body(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

	/** 공통 응답 형태의 오류인지: 상태 코드, success false, data null, 사용자에게 보여 줄 문구 */
	public static void expectError(ResultActions result, int status, String message) throws Exception {
		result.andExpect(status().is(status))
				.andExpect(jsonPath("$.success").value(false))
				.andExpect(jsonPath("$.data").value(nullValue()))
				.andExpect(jsonPath("$.message").value(message));
	}

	// ---- DB ----

	public Long userId(String username) {
		return jdbc.queryForObject("select id from users where username = ?", Long.class, username);
	}

	public void setRole(String username, String role) {
		jdbc.update("update users set role = ? where username = ?", role, username);
	}

	public void setAuthority(String username, String authority) {
		jdbc.update("update users set authority = ? where username = ?", authority, username);
	}

	/** 숨김은 신고 3건이나 관리자 처리로만 생기므로, 신고 행 없이 숨김 상태만 만들 때 쓴다 */
	public void hidePost(Long postId) {
		jdbc.update("update community_post set hidden_at = current_timestamp where id = ?", postId);
	}

	public void hideComment(Long commentId) {
		jdbc.update("update community_comment set hidden_at = current_timestamp where id = ?", commentId);
	}

	/** API를 거치지 않고 삭제 표시만 남긴다. 작성자 확인 없이 삭제 상태를 만들 때 쓴다 */
	public void markPostDeleted(Long postId) {
		jdbc.update("update community_post set deleted_at = current_timestamp where id = ?", postId);
	}

	public void markCommentDeleted(Long commentId) {
		jdbc.update("update community_comment set deleted_at = current_timestamp where id = ?", commentId);
	}

	public Map<String, Object> postRow(Long postId) {
		return jdbc.queryForMap("select * from community_post where id = ?", postId);
	}

	public Map<String, Object> commentRow(Long commentId) {
		return jdbc.queryForMap("select * from community_comment where id = ?", commentId);
	}

	/** type이 POST면 글 행, 아니면 댓글 행 */
	public Map<String, Object> targetRow(String type, Long targetId) {
		return type.equals("POST") ? postRow(targetId) : commentRow(targetId);
	}

	public List<Map<String, Object>> reportRows(String type, Long targetId) {
		return jdbc.queryForList("select * from community_report where target_type = ? and target_id = ? order by id", type, targetId);
	}

	/** 커뮤니티 테이블 세 개의 모든 행. 거부된 요청 앞뒤로 비교해 아무것도 바뀌지 않았는지 본다 */
	public String snapshot() {
		return List.of(
				jdbc.queryForList("select * from community_post order by id"),
				jdbc.queryForList("select * from community_comment order by id"),
				jdbc.queryForList("select * from community_report order by id")).toString();
	}

	/** 신고·댓글·글을 모두 지운다. 답글이 부모를 가리키므로 parent_id를 먼저 비운다 */
	public void deleteCommunityRows() {
		jdbc.update("delete from community_report");
		jdbc.update("update community_comment set parent_id = null");
		jdbc.update("delete from community_comment");
		jdbc.update("delete from community_post");
	}

	/** 커뮤니티 행과 모든 사용자를 지운다. 테스트마다 계정을 새로 만드는 클래스의 정리용이다 */
	public void deleteCommunityRowsAndUsers() {
		deleteCommunityRows();
		jdbc.update("delete from users");
	}

	/** token이 null이면 Authorization 헤더 없이 보낸다 */
	private ResultActions perform(MockHttpServletRequestBuilder request, String token) throws Exception {
		return mockMvc.perform(token == null ? request : request.header("Authorization", token));
	}
}
