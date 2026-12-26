package com.example.delivflowbackend.workspace.invitation.email;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;
import java.util.UUID;

public interface InvitationEmailDeliveryRepository extends JpaRepository<InvitationEmailDelivery, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<InvitationEmailDelivery> findByEventId(String eventId);
}
