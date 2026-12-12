package com.dopamine.userservice.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * Append-only trace of a student's email change attempts.
 */
@Entity
@Table(name = "email_change_history")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailChangeHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Insertion order, assigned by the database; breaks created_at ties. */
    @Column(name = "seq", insertable = false, updatable = false)
    private Long seq;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "old_email", nullable = false, updatable = false)
    private String oldEmail;

    @Column(name = "new_email", nullable = false, updatable = false)
    private String newEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "event", nullable = false, updatable = false, length = 20)
    private EmailChangeEvent event;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
