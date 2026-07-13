package com.dms.oms.repository;

import com.dms.oms.entity.OmsStatusCallback;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface OmsStatusCallbackRepository extends JpaRepository<OmsStatusCallback, UUID> {

    Page<OmsStatusCallback> findByOmsOrderId(String omsOrderId, Pageable pageable);

    Page<OmsStatusCallback> findByIsDelivered(Boolean isDelivered, Pageable pageable);

    // Pending retries — due now, not yet delivered, not exhausted
    @Query("""
        SELECT c FROM OmsStatusCallback c
        WHERE c.isDelivered = false
          AND c.attemptCount < c.maxAttempts
          AND (c.nextRetryAt IS NULL OR c.nextRetryAt <= :now)
        ORDER BY c.createdAt ASC
    """)
    List<OmsStatusCallback> findPendingRetries(@Param("now") LocalDateTime now);

    // Exhausted callbacks — need manual intervention
    @Query("""
        SELECT c FROM OmsStatusCallback c
        WHERE c.isDelivered = false
          AND c.attemptCount >= c.maxAttempts
        ORDER BY c.createdAt DESC
    """)
    Page<OmsStatusCallback> findExhaustedCallbacks(Pageable pageable);

    long countByIsDeliveredAndOmsOrderId(Boolean isDelivered, String omsOrderId);

    List<OmsStatusCallback> findByDmsOrderId(UUID dmsOrderId);
}
