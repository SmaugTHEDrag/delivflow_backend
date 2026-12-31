package com.example.delivflowbackend.deliverable.repository;

import com.example.delivflowbackend.deliverable.entity.Notification;
import com.example.delivflowbackend.deliverable.entity.NotificationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findByUserIdOrderByCreatedAtDesc(UUID userId);
    List<Notification> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);
    Optional<Notification> findByIdAndUserId(UUID id, UUID userId);
    long countByUserIdAndReadAtIsNull(UUID userId);

    @Modifying
    @Query("""
            update Notification n
            set n.readAt = :now, n.status = :status
            where n.user.id = :userId and n.readAt is null
            """)
    int markAllReadForUser(
            @Param("userId") UUID userId,
            @Param("now") Instant now,
            @Param("status") NotificationStatus status);
}
