package com.dms.oms.repository;

import com.dms.oms.entity.OmsIncomingOrder;
import com.dms.oms.enums.MappingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface OmsIncomingOrderRepository extends JpaRepository<OmsIncomingOrder, UUID> {

    Optional<OmsIncomingOrder> findByOmsOrderId(String omsOrderId);

    boolean existsByOmsOrderId(String omsOrderId);

    Page<OmsIncomingOrder> findByMappingStatus(MappingStatus status, Pageable pageable);

    Page<OmsIncomingOrder> findByStoreCode(String storeCode, Pageable pageable);

    @Modifying
    @Query("""
        UPDATE OmsIncomingOrder o
        SET o.mappingStatus = :status,
            o.dmsOrderId = :dmsOrderId,
            o.mappedAt = CURRENT_TIMESTAMP
        WHERE o.id = :id
    """)
    void markAsMapped(
            @Param("id") UUID id,
            @Param("dmsOrderId") UUID dmsOrderId,
            @Param("status") MappingStatus status
    );

    @Modifying
    @Query("""
        UPDATE OmsIncomingOrder o
        SET o.mappingStatus = 'FAILED', o.mappingError = :error
        WHERE o.id = :id
    """)
    void markAsFailed(@Param("id") UUID id, @Param("error") String error);
}
