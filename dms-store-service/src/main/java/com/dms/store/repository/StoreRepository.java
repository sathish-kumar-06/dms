package com.dms.store.repository;

import com.dms.store.entity.Store;
import com.dms.store.enums.StoreStatus;
import com.dms.store.enums.StoreType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface StoreRepository extends JpaRepository<Store, UUID> {

    Optional<Store> findByStoreCode(String storeCode);

    boolean existsByStoreCode(String storeCode);

    List<Store> findByStatus(StoreStatus status);

    List<Store> findByZoneId(UUID zoneId);

    Page<Store> findByZoneId(UUID zoneId, Pageable pageable);

    @Query("""
        SELECT s FROM Store s
        JOIN s.zone z
        WHERE (:zoneId    IS NULL OR s.zone.id   = :zoneId)
          AND (:status    IS NULL OR s.status     = :status)
          AND (:storeType IS NULL OR s.storeType  = :storeType)
          AND (:city      IS NULL OR LOWER(s.city) = LOWER(:city))
          AND (:search    IS NULL OR
               LOWER(s.storeName) LIKE LOWER(CONCAT('%',:search,'%')) OR
               LOWER(s.storeCode) LIKE LOWER(CONCAT('%',:search,'%')))
        ORDER BY s.storeCode ASC
    """)
    Page<Store> searchStores(
            @Param("zoneId")    UUID zoneId,
            @Param("status")    StoreStatus status,
            @Param("storeType") StoreType storeType,
            @Param("city")      String city,
            @Param("search")    String search,
            Pageable pageable
    );

    // Used by Order Service and Driver Service to look up store by code quickly
    @Query("SELECT s FROM Store s JOIN FETCH s.zone WHERE s.storeCode = :code")
    Optional<Store> findByStoreCodeWithZone(@Param("code") String code);

    @Modifying
    @Query("UPDATE Store s SET s.status = :status WHERE s.id = :id")
    void updateStatus(@Param("id") UUID id, @Param("status") StoreStatus status);

    // Nearest stores by lat/lon — uses basic distance formula
    // For production consider PostGIS extension
    @Query("""
        SELECT s FROM Store s
        WHERE s.status = 'ACTIVE'
          AND s.latitude IS NOT NULL AND s.longitude IS NOT NULL
        ORDER BY (
            POWER(s.latitude  - :lat, 2) +
            POWER(s.longitude - :lon, 2)
        ) ASC
    """)
    List<Store> findNearestActiveStores(
            @Param("lat") double latitude,
            @Param("lon") double longitude,
            Pageable pageable
    );
}
