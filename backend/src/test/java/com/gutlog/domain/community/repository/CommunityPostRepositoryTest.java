package com.gutlog.domain.community.repository;

import com.gutlog.domain.community.entity.BoardType;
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
 * 게시글 리포지토리. 저장·조회와 수정·숨김·삭제 표시가 실제 H2에 남는지 확인한다. (C02, design.md 2장)
 */
@DataJpaTest
class CommunityPostRepositoryTest {

	@Autowired UserRepository userRepository;
	@Autowired CommunityPostRepository postRepository;
	@Autowired EntityManager em;

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 12, 0);

	private User author;

	@BeforeEach
	void setUp() {
		author = userRepository.save(User.create("patient", "ENCODED", "장건강", Role.PATIENT, IbdType.CROHNS_DISEASE));
	}

	private CommunityPost reload(CommunityPost post) {
		em.flush();
		em.clear();
		return postRepository.findById(post.getId()).orElseThrow();
	}

	@Test
	@DisplayName("저장·조회 - 게시판·작성자·제목·본문이 저장되고, 수정·숨김·삭제 시각은 비어 있다")
	void saveAndFind() {
		CommunityPost saved = postRepository.save(CommunityPost.create(BoardType.PATIENT, author, "제목", "본문"));

		CommunityPost found = reload(saved);

		assertThat(found.getBoard()).isEqualTo(BoardType.PATIENT);
		assertThat(found.getAuthor().getId()).isEqualTo(author.getId());
		assertThat(found.getAuthor().getNickname()).isEqualTo("장건강");
		assertThat(found.getTitle()).isEqualTo("제목");
		assertThat(found.getContent()).isEqualTo("본문");
		assertThat(found.getCreatedAt()).isNotNull();
		assertThat(found.getEditedAt()).isNull();
		assertThat(found.getHiddenAt()).isNull();
		assertThat(found.getDeletedAt()).isNull();
		assertThat(found.isEdited()).isFalse();
		assertThat(found.isHidden()).isFalse();
		assertThat(found.isDeleted()).isFalse();
	}

	@Test
	@DisplayName("최대 길이 - 제목 100자, 본문 5000자를 저장할 수 있다")
	void saveMaxLength() {
		String title = "가".repeat(100);
		String content = "나".repeat(5000);

		CommunityPost found = reload(postRepository.save(CommunityPost.create(BoardType.FREE, author, title, content)));

		assertThat(found.getTitle()).isEqualTo(title);
		assertThat(found.getContent()).isEqualTo(content);
	}

	@Test
	@DisplayName("수정 - 제목·본문이 바뀌고 수정 시각이 남으며 게시판은 그대로다")
	void edit() {
		CommunityPost saved = postRepository.save(CommunityPost.create(BoardType.QUESTION, author, "제목", "본문"));
		saved.edit("새 제목", "새 본문", NOW);

		CommunityPost found = reload(saved);

		assertThat(found.getTitle()).isEqualTo("새 제목");
		assertThat(found.getContent()).isEqualTo("새 본문");
		assertThat(found.getEditedAt()).isEqualTo(NOW);
		assertThat(found.isEdited()).isTrue();
		assertThat(found.getBoard()).isEqualTo(BoardType.QUESTION);
	}

	@Test
	@DisplayName("숨김 - 숨긴 시각이 남고, 다시 숨겨도 처음 시각이 그대로다. 숨김을 풀면 비워진다")
	void hideAndUnhide() {
		CommunityPost saved = postRepository.save(CommunityPost.create(BoardType.FREE, author, "제목", "본문"));
		saved.hide(NOW);
		saved.hide(NOW.plusHours(1));

		CommunityPost hidden = reload(saved);
		assertThat(hidden.getHiddenAt()).isEqualTo(NOW);
		assertThat(hidden.isHidden()).isTrue();

		hidden.unhide();
		CommunityPost shown = reload(hidden);
		assertThat(shown.getHiddenAt()).isNull();
		assertThat(shown.isHidden()).isFalse();
	}

	@Test
	@DisplayName("삭제 - 행은 남고 삭제 시각만 채워진다")
	void softDelete() {
		CommunityPost saved = postRepository.save(CommunityPost.create(BoardType.FREE, author, "제목", "본문"));
		saved.delete(NOW);

		CommunityPost found = reload(saved);

		assertThat(found.getDeletedAt()).isEqualTo(NOW);
		assertThat(found.isDeleted()).isTrue();
		assertThat(found.getTitle()).isEqualTo("제목");
		assertThat(postRepository.count()).isEqualTo(1);
	}
}
