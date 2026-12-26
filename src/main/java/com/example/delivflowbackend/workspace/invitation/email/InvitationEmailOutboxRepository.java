package com.example.delivflowbackend.workspace.invitation.email;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvitationEmailOutboxRepository extends JpaRepository<InvitationEmailOutbox, UUID> {
    Optional<InvitationEmailOutbox> findByEventId(String eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select e from InvitationEmailOutbox e
            where e.status in ('PENDING', 'RETRY')
              and e.nextAttemptAt <= :now
            order by e.createdAt asc
            """)
    List<InvitationEmailOutbox> findReady(@Param("now") Instant now);
}
