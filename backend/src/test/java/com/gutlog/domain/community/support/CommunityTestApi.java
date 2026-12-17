package com.gutlog.domain.community.support;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 커뮤니티 통합 테스트의 공통 도우미. 실제 API로 가입·로그인·글·댓글·신고·관리자 처리를 하고, API로 만들 수 없는 상태(관리자 권한, 숨김)는 DB로 바꾼다.
 * 스프링 빈이 아니다. 테스트가 MockMvc와 JdbcTemplate을 넘겨 직접 만든다 (테스트 소스의 @Component는 모든 테스트 컨텍스트에 등록되므로).
 * 요청 메서드는 결과를 검사하지 않고 ResultActions를 돌려준다. 검사는 부르는 테스트가 한다.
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
		String ibdType = role.equals("PATIENT") ? ", \"ibdType\": \"CROHNS_DISEASE\"" : "";
		mockMvc.perform(post("/api/users/signup").contentType(MediaType.APPLICATION_JSON).content("""
						{"username": "%s", "password": "password123", "nickname": "%s", "role": "%s"%s}
						""".formatted(username, nickname, role, ibdType)))
				.andExpect(status().isOk());
		return login(username);
	}

	/** 가입한 뒤 DB에서 관리자로 바꾸고 로그인한다. 토큰에 ADMIN 권한이 들어가도록 바꾼 다음에 로그인한다 */
	public String signupAdminAndLogin(String username, String nickname, String role) throws Exception {
		signupAndLogin(username, nickname, role);
		setAuthority(username, "ADMIN");
		return login(username);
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

	public ResultActions createPost(String token, String board) throws Exception {
		return perform(post(POSTS).contentType(MediaType.APPLICATION_JSON).content("""
				{"board": "%s", "title": "제목", "content": "본문"}
				""".formatted(board)), token);
	}

	public ResultActions updatePost(String token, Long postId) throws Exception {
		return perform(put(POSTS + "/" + postId).contentType(MediaType.APPLICATION_JSON).content("""
				{"title": "고친 제목", "content": "고친 본문"}
				"""), token);
	}

	public ResultActions deletePost(String token, Long postId) throws Exception {
		return perform(delete(POSTS + "/" + postId), token);
	}

	// ---- 댓글 ----

	public ResultActions comments(String token, Long postId) throws Exception {
		return perform(get(POSTS + "/" + postId + "/comments"), token);
	}

	/** parentId가 null이면 최상위 댓글, 아니면 그 댓글의 답글을 단다 */
	public ResultActions createComment(String token, Long postId, Long parentId) throws Exception {
		String parent = parentId == null ? "" : ", \"parentId\": " + parentId;
		return perform(post(POSTS + "/" + postId + "/comments").contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"댓글\"" + parent + "}"), token);
	}

	public ResultActions updateComment(String token, Long commentId) throws Exception {
		return perform(put(COMMENTS + "/" + commentId).contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"고친 댓글\"}"), token);
	}

	public ResultActions deleteComment(String token, Long commentId) throws Exception {
		return perform(delete(COMMENTS + "/" + commentId), token);
	}

	// ---- 신고·관리자 ----

	/** type은 POST 또는 COMMENT. 사유는 SPAM이다 */
	public ResultActions report(String token, String type, Long targetId) throws Exception {
		return perform(post(REPORTS).contentType(MediaType.APPLICATION_JSON).content("""
				{"targetType": "%s", "targetId": %d, "reason": "SPAM"}
				""".formatted(type, targetId)), token);
	}

	/** status는 PENDING 또는 HIDDEN */
	public ResultActions adminReports(String token, String status) throws Exception {
		return perform(get(ADMIN_REPORTS).param("status", status), token);
	}

	/** action은 hide, dismiss, restore */
	public ResultActions adminProcess(String token, String action, String type, Long targetId) throws Exception {
		return perform(patch(ADMIN_REPORTS + "/" + type + "/" + targetId + "/" + action), token);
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

	public Map<String, Object> postRow(Long postId) {
		return jdbc.queryForMap("select * from community_post where id = ?", postId);
	}

	public Map<String, Object> commentRow(Long commentId) {
		return jdbc.queryForMap("select * from community_comment where id = ?", commentId);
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

	private ResultActions perform(MockHttpServletRequestBuilder request, String token) throws Exception {
		return mockMvc.perform(token == null ? request : request.header("Authorization", token));
	}
}
