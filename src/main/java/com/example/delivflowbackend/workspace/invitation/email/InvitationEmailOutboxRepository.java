package com.example.delivflowbackend.workspace.invitation.email;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvitationEmailOutboxRepository extends JpaRepository<InvitationEmailOutbox, UUID> {
    Optional<InvitationEmailOutbox> findByEventId(String eventId);

    @Query(value = """
            SELECT * FROM workspace_invitation_email_outbox
            WHERE status IN ('PENDING', 'RETRY')
              AND next_attempt_at <= :now
            ORDER BY created_at ASC
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<InvitationEmailOutbox> findReadyBatch(@Param("now") Instant now, @Param("limit") int limit);

    @Modifying
    @Query("""
            delete from InvitationEmailOutbox e
            where e.status in ('SENT', 'FAILED')
              and e.updatedAt < :cutoff
            """)
    int deleteCompletedBefore(@Param("cutoff") Instant cutoff);
}
