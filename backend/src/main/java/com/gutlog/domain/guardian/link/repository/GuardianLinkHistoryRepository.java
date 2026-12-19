package com.gutlog.domain.guardian.link.repository;

import com.gutlog.domain.guardian.link.entity.GuardianLinkHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GuardianLinkHistoryRepository extends JpaRepository<GuardianLinkHistory, Long> {
}
