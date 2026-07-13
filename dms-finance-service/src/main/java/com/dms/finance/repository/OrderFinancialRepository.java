package com.dms.finance.repository;

import com.dms.finance.entity.OrderFinancial;
import com.dms.finance.enums.CodStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderFinancialRepository extends JpaRepository<OrderFinancial, UUID> {

    Optional<OrderFinancial> findByOrderId(UUID orderId);
    Optional<OrderFinancial> findByTrackingCode(String trackingCode);

    // Unpaid driver commissions for payout batch
    @Query("SELECT f FROM OrderFinancial f WHERE f.driverPaidOut = FALSE AND f.driverId = :driverId AND f.codStatus IN ('COLLECTED','WAIVED')")
    List<OrderFinancial> findUnpaidByDriver(@Param("driverId") UUID driverId);

    // All unpaid across all drivers for batch payout
    @Query("SELECT f FROM OrderFinancial f WHERE f.driverPaidOut = FALSE AND f.driverType = :driverType AND f.codStatus IN ('COLLECTED','WAIVED') AND f.createdAt >= :since")
    List<OrderFinancial> findUnpaidDriverCommissions(@Param("driverType") String driverType, @Param("since") java.time.LocalDateTime since);

    // Store orders not yet invoiced
    @Query("SELECT f FROM OrderFinancial f WHERE f.storeInvoiced = FALSE AND f.storeId = :storeId AND f.codStatus IN ('COLLECTED','WAIVED')")
    List<OrderFinancial> findUninvoicedByStore(@Param("storeId") UUID storeId);

    // Unreconciled CASH orders — for daily reconciliation
    @Query("SELECT f FROM OrderFinancial f WHERE f.reconciled = FALSE AND f.paymentMethod = 'CASH' AND f.codStatus <> 'PENDING'")
    List<OrderFinancial> findUnreconciled();

    @Query("""
        SELECT f FROM OrderFinancial f
        WHERE (:storeId IS NULL OR f.storeId = :storeId)
          AND (:driverId IS NULL OR f.driverId = :driverId)
          AND (:codStatus IS NULL OR f.codStatus = :codStatus)
          AND (:from IS NULL OR CAST(f.createdAt AS date) >= :from)
          AND (:to IS NULL OR CAST(f.createdAt AS date) <= :to)
        ORDER BY f.createdAt DESC
    """)
    Page<OrderFinancial> search(
            @Param("storeId")   UUID storeId,
            @Param("driverId")  UUID driverId,
            @Param("codStatus") CodStatus codStatus,
            @Param("from")      LocalDate from,
            @Param("to")        LocalDate to,
            Pageable pageable
    );

    // Summary totals for dashboard
    @Query("""
        SELECT
            SUM(f.deliveryFee) AS totalRevenue,
            SUM(f.codAmount)   AS totalCodExpected,
            SUM(f.codCollected) AS totalCodCollected,
            SUM(f.driverCommission) AS totalCommissions,
            COUNT(f) AS orderCount
        FROM OrderFinancial f
        WHERE CAST(f.createdAt AS date) BETWEEN :from AND :to
    """)
    Object[] getSummary(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
