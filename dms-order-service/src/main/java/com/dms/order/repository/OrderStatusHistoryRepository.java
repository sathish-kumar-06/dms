package com.dms.order.repository;

import com.dms.order.entity.OrderStatusHistory;
import com.dms.order.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, UUID> {

    List<OrderStatusHistory> findByOrderIdOrderByCreatedAtAsc(UUID orderId);

    @Query("SELECT h FROM OrderStatusHistory h WHERE h.order.id = :orderId AND h.status = :status ORDER BY h.createdAt DESC")
    List<OrderStatusHistory> findByOrderAndStatus(@Param("orderId") UUID orderId, @Param("status") OrderStatus status);

    @Modifying
    @Query("UPDATE OrderStatusHistory h SET h.omsNotified = true, h.omsNotifiedAt = CURRENT_TIMESTAMP WHERE h.id = :id")
    void markOmsNotified(@Param("id") UUID id);
}
