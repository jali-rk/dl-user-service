package com.dopamine.userservice.repository;

import com.dopamine.userservice.domain.EmailChangeHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EmailChangeHistoryRepository extends JpaRepository<EmailChangeHistory, UUID> {

    List<EmailChangeHistory> findByUserIdOrderByCreatedAtAsc(UUID userId);
}
