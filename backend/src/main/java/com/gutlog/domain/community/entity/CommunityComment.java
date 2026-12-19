package com.gutlog.domain.community.entity;

import com.gutlog.domain.user.entity.User;
import com.gutlog.global.common.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 커뮤니티 댓글과 답글. (design.md 2장)
 * parent가 null이면 최상위 댓글, 아니면 답글이다. parent는 최상위 댓글만 가리킬 수 있고, 이 검사는 서비스가 한다 (D4).
 * 답글 목록 컬렉션은 두지 않는다. 글의 댓글을 한 번에 읽어 서비스에서 parent_id로 묶는다 (6.6).
 * 지우지 않고 deleted_at만 채운다. 글을 지워도 댓글 행은 그대로 둔다 (6.7).
 */
@Entity
@Getter
@Table(name = "community_comment",
		indexes = @Index(name = "idx_community_comment_post_id", columnList = "post_id, id"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommunityComment extends BaseTimeEntity implements ReportTarget {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "post_id", nullable = false)
	private CommunityPost post;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "author_id", nullable = false)
	private User author;

	/** 답글이 달린 최상위 댓글. null이면 이 댓글이 최상위 댓글이다. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "parent_id")
	private CommunityComment parent;

	@Column(nullable = false, length = 1000)
	private String content;

	/** 작성자가 마지막으로 고친 시각. null이면 고친 적 없다 (D7). */
	private LocalDateTime editedAt;

	/** 숨긴 시각. null이면 보인다. */
	private LocalDateTime hiddenAt;

	/** 삭제한 시각. null이면 삭제되지 않았다. */
	private LocalDateTime deletedAt;

	private CommunityComment(CommunityPost post, User author, CommunityComment parent, String content) {
		this.post = post;
		this.author = author;
		this.parent = parent;
		this.content = content;
	}

	/** 최상위 댓글 */
	public static CommunityComment create(CommunityPost post, User author, String content) {
		return new CommunityComment(post, author, null, content);
	}

	/** 답글. parent가 같은 글의 최상위 댓글인지는 서비스가 확인한다. */
	public static CommunityComment reply(CommunityPost post, User author, CommunityComment parent, String content) {
		return new CommunityComment(post, author, parent, content);
	}

	/** 내용을 교체하고 고친 시각을 남긴다. */
	public void edit(String content, LocalDateTime now) {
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

	public boolean isReply() {
		return parent != null;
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
