package com.gutlog.domain.guardian.link.repository;

import com.gutlog.domain.guardian.link.entity.GuardianShareConsent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GuardianShareConsentRepository extends JpaRepository<GuardianShareConsent, Long> {
}
