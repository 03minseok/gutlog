package com.gutlog.domain.community.entity;

import com.gutlog.domain.user.entity.User;
import com.gutlog.global.common.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 커뮤니티 게시글. (design.md 2장)
 * 지우지 않고 deleted_at만 채운다 (Q11). 신고로 숨기면 hidden_at을 채운다 (Q18).
 * 게시판은 만든 뒤 바꿀 수 없다 (Q10).
 * 목록은 (board, id) 인덱스로 게시판별 id 내림차순 커서 조회를 한다 (6.4).
 */
@Entity
@Getter
@Table(name = "community_post",
		indexes = @Index(name = "idx_community_post_board_id", columnList = "board, id"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommunityPost extends BaseTimeEntity implements ReportTarget {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private BoardType board;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "author_id", nullable = false)
	private User author;

	@Column(nullable = false, length = 100)
	private String title;

	@Column(nullable = false, length = 5000)
	private String content;

	/** 작성자가 마지막으로 고친 시각. null이면 고친 적 없다. 숨김·삭제 때 바뀌는 updated_at과 따로 둔다 (D7). */
	private LocalDateTime editedAt;

	/** 숨긴 시각. null이면 보인다. */
	private LocalDateTime hiddenAt;

	/** 삭제한 시각. null이면 삭제되지 않았다. */
	private LocalDateTime deletedAt;

	private CommunityPost(BoardType board, User author, String title, String content) {
		this.board = board;
		this.author = author;
		this.title = title;
		this.content = content;
	}

	/** 새 글. 제목·본문의 공백 정리와 길이 검사는 요청 DTO와 서비스가 한다. */
	public static CommunityPost create(BoardType board, User author, String title, String content) {
		return new CommunityPost(board, author, title, content);
	}

	/** 제목과 본문을 전체 교체하고 고친 시각을 남긴다. 게시판은 바꾸지 않는다. */
	public void edit(String title, String content, LocalDateTime now) {
		this.title = title;
		this.content = content;
		this.editedAt = now;
	}

	/** 숨긴다. 이미 숨겨져 있으면 처음 숨긴 시각을 그대로 둔다. */
	public void hide(LocalDateTime now) {
		if (this.hiddenAt == null) {
			this.hiddenAt = now;
		}
	}

	/** 숨김을 푼다. (관리자 기각·되살리기) */
	public void unhide() {
		this.hiddenAt = null;
	}

	/** 삭제 표시를 남긴다. 행은 지우지 않는다. */
	public void delete(LocalDateTime now) {
		if (this.deletedAt == null) {
			this.deletedAt = now;
		}
	}

	public boolean isHidden() {
		return hiddenAt != null;
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	public boolean isEdited() {
		return editedAt != null;
	}
}
