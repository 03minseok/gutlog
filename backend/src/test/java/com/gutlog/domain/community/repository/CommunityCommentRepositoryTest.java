package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.BoardType;
import com.gutlog.domain.community.entity.CommunityComment;
import com.gutlog.domain.community.entity.CommunityPost;
import com.gutlog.domain.user.entity.IbdType;
import com.gutlog.domain.user.entity.Role;
import com.gutlog.domain.user.entity.User;
import com.gutlog.domain.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 댓글 리포지토리. 저장·조회, 답글의 parent 연결, 수정·숨김·삭제 표시를 실제 H2에서 확인한다. (C02, design.md 2장)
 */
@DataJpaTest
class CommunityCommentRepositoryTest {

	@Autowired UserRepository userRepository;
	@Autowired CommunityPostRepository postRepository;
	@Autowired CommunityCommentRepository commentRepository;
	@Autowired EntityManager em;

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 12, 0);

	private User patient;
	private User guardian;
	private CommunityPost post;

	@BeforeEach
	void setUp() {
		patient = userRepository.save(User.create("patient", "ENCODED", "장건강", Role.PATIENT, IbdType.CROHNS_DISEASE));
		guardian = userRepository.save(User.create("guardian", "ENCODED", "보호자", Role.GUARDIAN, null));
		post = postRepository.save(CommunityPost.create(BoardType.FREE, patient, "제목", "본문"));
	}

	private CommunityComment reload(CommunityComment comment) {
		em.flush();
		em.clear();
		return commentRepository.findById(comment.getId()).orElseThrow();
	}

	@Test
	@DisplayName("최상위 댓글 저장·조회 - 글·작성자·내용이 저장되고 parent는 비어 있다")
	void saveTopLevel() {
		CommunityComment saved = commentRepository.save(CommunityComment.create(post, guardian, "댓글"));

		CommunityComment found = reload(saved);

		assertThat(found.getPost().getId()).isEqualTo(post.getId());
		assertThat(found.getAuthor().getId()).isEqualTo(guardian.getId());
		assertThat(found.getContent()).isEqualTo("댓글");
		assertThat(found.getParent()).isNull();
		assertThat(found.isReply()).isFalse();
		assertThat(found.getCreatedAt()).isNotNull();
		assertThat(found.getEditedAt()).isNull();
		assertThat(found.getHiddenAt()).isNull();
		assertThat(found.getDeletedAt()).isNull();
	}

	@Test
	@DisplayName("답글 - parent가 최상위 댓글을 가리키고, 한 댓글에 답글을 여러 개 달 수 있다")
	void replies() {
		CommunityComment top = commentRepository.save(CommunityComment.create(post, guardian, "댓글"));
		CommunityComment reply1 = commentRepository.save(CommunityComment.reply(post, patient, top, "답글1"));
		CommunityComment reply2 = commentRepository.save(CommunityComment.reply(post, guardian, top, "답글2"));
		em.flush();
		em.clear();

		CommunityComment found1 = commentRepository.findById(reply1.getId()).orElseThrow();
		CommunityComment found2 = commentRepository.findById(reply2.getId()).orElseThrow();

		assertThat(found1.isReply()).isTrue();
		assertThat(found1.getParent().getId()).isEqualTo(top.getId());
		assertThat(found1.getPost().getId()).isEqualTo(post.getId());
		assertThat(found2.getParent().getId()).isEqualTo(top.getId());
		assertThat(commentRepository.findById(top.getId()).orElseThrow().getParent()).isNull();
		assertThat(commentRepository.count()).isEqualTo(3);
	}

	@Test
	@DisplayName("최대 길이 - 내용 1000자를 저장할 수 있다")
	void saveMaxLength() {
		String content = "가".repeat(1000);

		CommunityComment found = reload(commentRepository.save(CommunityComment.create(post, guardian, content)));

		assertThat(found.getContent()).isEqualTo(content);
	}

	@Test
	@DisplayName("수정·숨김·삭제 - 각 시각이 남고, 삭제해도 행과 답글의 parent 연결은 그대로다")
	void editHideDelete() {
		CommunityComment top = commentRepository.save(CommunityComment.create(post, guardian, "댓글"));
		CommunityComment reply = commentRepository.save(CommunityComment.reply(post, patient, top, "답글"));
		top.edit("고친 댓글", NOW);
		top.hide(NOW.plusMinutes(1));
		top.delete(NOW.plusMinutes(2));

		CommunityComment found = reload(top);

		assertThat(found.getContent()).isEqualTo("고친 댓글");
		assertThat(found.getEditedAt()).isEqualTo(NOW);
		assertThat(found.isEdited()).isTrue();
		assertThat(found.getHiddenAt()).isEqualTo(NOW.plusMinutes(1));
		assertThat(found.getDeletedAt()).isEqualTo(NOW.plusMinutes(2));
		assertThat(commentRepository.findById(reply.getId()).orElseThrow().getParent().getId()).isEqualTo(top.getId());
	}

	@Test
	@DisplayName("글 삭제 - 글에 삭제 표시를 해도 댓글 행은 그대로 남는다")
	void postSoftDeleteKeepsComments() {
		CommunityComment comment = commentRepository.save(CommunityComment.create(post, guardian, "댓글"));
		post.delete(NOW);

		CommunityComment found = reload(comment);

		assertThat(found.getDeletedAt()).isNull();
		assertThat(found.getPost().isDeleted()).isTrue();
	}
}
