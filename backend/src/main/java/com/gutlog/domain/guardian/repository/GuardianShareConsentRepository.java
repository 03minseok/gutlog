package com.gutlog.domain.guardian.repository;

import com.gutlog.domain.guardian.entity.GuardianShareConsent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GuardianShareConsentRepository extends JpaRepository<GuardianShareConsent, Long> {
}
