package com.dms.order.repository;

import com.dms.order.entity.DeliveryOrder;
import com.dms.order.enums.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
public interface DeliveryOrderRepository extends JpaRepository<DeliveryOrder, UUID> {

    Optional<DeliveryOrder> findByOmsOrderId(String omsOrderId);
    Optional<DeliveryOrder> findByTrackingCode(String trackingCode);
    boolean existsByOmsOrderId(String omsOrderId);

    // ── Store queries ─────────────────────────────────────
    Page<DeliveryOrder> findByStoreIdOrderByCreatedAtDesc(UUID storeId, Pageable pageable);
    Page<DeliveryOrder> findByStoreIdAndStatusOrderByCreatedAtDesc(UUID storeId, OrderStatus status, Pageable pageable);

    // ── Driver queries ────────────────────────────────────
    List<DeliveryOrder> findByDriverIdAndStatusIn(UUID driverId, List<OrderStatus> statuses);
    Page<DeliveryOrder> findByDriverIdOrderByCreatedAtDesc(UUID driverId, Pageable pageable);

    // ── SLA breach detection ──────────────────────────────
    @Query("""
        SELECT o FROM DeliveryOrder o
        WHERE o.isSlaBreached = false
          AND o.slaBreachAt <= :now
          AND o.status NOT IN ('DELIVERED','CANCELLED','RETURNED_TO_STORE')
    """)
    List<DeliveryOrder> findBreachedSlaOrders(@Param("now") LocalDateTime now);

    // ── Orders stuck in pre-dispatch states ───────────────
    @Query("""
        SELECT o FROM DeliveryOrder o
        WHERE o.status IN ('OMS_RECEIVED','STORE_NOTIFIED','PACKAGE_READY','READY_TO_DISPATCH')
          AND o.createdAt < :threshold
        ORDER BY o.createdAt ASC
    """)
    List<DeliveryOrder> findStuckOrders(@Param("threshold") LocalDateTime threshold);

    // ── Rich search ───────────────────────────────────────
    @Query("""
        SELECT o FROM DeliveryOrder o
        WHERE (:storeId    IS NULL OR o.storeId = :storeId)
          AND (:driverId   IS NULL OR o.driverId = :driverId)
          AND (:status     IS NULL OR o.status = :status)
          AND (:orderType  IS NULL OR o.orderType = :orderType)
          AND (:paymentType IS NULL OR o.paymentType = :paymentType)
          AND (:from       IS NULL OR o.createdAt >= :from)
          AND (:to         IS NULL OR o.createdAt <= :to)
          AND (:search     IS NULL OR
               LOWER(o.trackingCode)   LIKE LOWER(CONCAT('%',:search,'%')) OR
               LOWER(o.omsOrderId)     LIKE LOWER(CONCAT('%',:search,'%')) OR
               LOWER(o.customerName)   LIKE LOWER(CONCAT('%',:search,'%')) OR
               LOWER(o.customerPhone)  LIKE LOWER(CONCAT('%',:search,'%')))
        ORDER BY o.createdAt DESC
    """)
    Page<DeliveryOrder> searchOrders(
            @Param("storeId")     UUID storeId,
            @Param("driverId")    UUID driverId,
            @Param("status")      OrderStatus status,
            @Param("orderType")   OrderType orderType,
            @Param("paymentType") PaymentType paymentType,
            @Param("from")        LocalDateTime from,
            @Param("to")          LocalDateTime to,
            @Param("search")      String search,
            Pageable pageable
    );

    // ── Modifying ─────────────────────────────────────────
    @Modifying
    @Query("""
        UPDATE DeliveryOrder o SET
            o.status = :status,
            o.previousStatus = :previousStatus
        WHERE o.id = :id
    """)
    void updateStatus(
            @Param("id") UUID id,
            @Param("status") OrderStatus status,
            @Param("previousStatus") OrderStatus previousStatus
    );

    @Modifying
    @Query("UPDATE DeliveryOrder o SET o.isSlaBreached = true WHERE o.id = :id")
    void markSlaBreached(@Param("id") UUID id);

    @Modifying
    @Query("""
        UPDATE DeliveryOrder o SET
            o.driverId = :driverId,
            o.driverType = :driverType,
            o.vendorId = :vendorId,
            o.vehicleId = :vehicleId,
            o.status = 'DRIVER_ASSIGNED',
            o.previousStatus = o.status
        WHERE o.id = :orderId
    """)
    void assignDriver(
            @Param("orderId")    UUID orderId,
            @Param("driverId")   UUID driverId,
            @Param("driverType") String driverType,
            @Param("vendorId")   UUID vendorId,
            @Param("vehicleId")  UUID vehicleId
    );

    // ── Analytics ─────────────────────────────────────────
    @Query("SELECT COUNT(o) FROM DeliveryOrder o WHERE o.storeId = :storeId AND o.status = :status")
    long countByStoreAndStatus(@Param("storeId") UUID storeId, @Param("status") OrderStatus status);

    @Query("""
        SELECT o.status, COUNT(o) FROM DeliveryOrder o
        WHERE o.storeId = :storeId
          AND o.createdAt >= :from
        GROUP BY o.status
    """)
    List<Object[]> countByStatusForStore(@Param("storeId") UUID storeId, @Param("from") LocalDateTime from);
}
