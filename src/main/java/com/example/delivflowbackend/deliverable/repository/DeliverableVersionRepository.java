package com.example.delivflowbackend.deliverable.repository;

import com.example.delivflowbackend.deliverable.entity.DeliverableVersion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeliverableVersionRepository extends JpaRepository<DeliverableVersion, UUID> {
    List<DeliverableVersion> findByDeliverableIdOrderByVersionNoAsc(UUID deliverableId);
    List<DeliverableVersion> findByDeliverableIdInOrderByVersionNoAsc(Collection<UUID> deliverableIds);
    Optional<DeliverableVersion> findTopByDeliverableIdOrderByVersionNoDesc(UUID deliverableId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from DeliverableVersion v where v.id = :id")
    Optional<DeliverableVersion> findByIdForUpdate(@Param("id") UUID id);
}
