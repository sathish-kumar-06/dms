package com.dms.dispatch.repository;

import com.dms.dispatch.entity.DispatchOffer;
import com.dms.dispatch.enums.OfferStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DispatchOfferRepository extends JpaRepository<DispatchOffer, UUID> {

    List<DispatchOffer> findByAttemptIdOrderBySentAtAsc(UUID attemptId);

    Optional<DispatchOffer> findByAttemptIdAndDriverIdAndStatus(
            UUID attemptId, UUID driverId, OfferStatus status);

    // All open offers for a driver (to prevent double-offering)
    List<DispatchOffer> findByDriverIdAndStatus(UUID driverId, OfferStatus status);

    // Expired SENT offers — for scheduler cleanup
    @Query("SELECT o FROM DispatchOffer o WHERE o.status = 'SENT' AND o.expiresAt <= :now")
    List<DispatchOffer> findExpiredOffers(@Param("now") LocalDateTime now);

    @Modifying
    @Query("UPDATE DispatchOffer o SET o.status = :status, o.respondedAt = CURRENT_TIMESTAMP, o.rejectionReason = :reason WHERE o.id = :id")
    void updateStatus(@Param("id") UUID id, @Param("status") OfferStatus status, @Param("reason") String reason);

    @Modifying
    @Query("UPDATE DispatchOffer o SET o.status = 'EXPIRED' WHERE o.status = 'SENT' AND o.expiresAt <= :now")
    int expireOldOffers(@Param("now") LocalDateTime now);

    // Cancel all open offers on an attempt (when assigned or cancelled)
    @Modifying
    @Query("UPDATE DispatchOffer o SET o.status = 'CANCELLED' WHERE o.attempt.id = :attemptId AND o.status = 'SENT'")
    void cancelOpenOffers(@Param("attemptId") UUID attemptId);

    boolean existsByAttemptIdAndDriverIdAndStatusIn(UUID attemptId, UUID driverId, List<OfferStatus> statuses);
}
