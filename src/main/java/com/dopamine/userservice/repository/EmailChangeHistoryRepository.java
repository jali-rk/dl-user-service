package com.dopamine.userservice.repository;

import com.dopamine.userservice.domain.EmailChangeEvent;
import com.dopamine.userservice.domain.EmailChangeHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface EmailChangeHistoryRepository extends JpaRepository<EmailChangeHistory, UUID> {

    List<EmailChangeHistory> findByUserIdOrderBySeqAsc(UUID userId);

    boolean existsByUserIdAndEventAndCreatedAtAfter(UUID userId, EmailChangeEvent event, Instant after);
}
