package com.dms.store.repository;

import com.dms.store.entity.Zone;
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
public interface ZoneRepository extends JpaRepository<Zone, UUID> {

    Optional<Zone> findByZoneCode(String zoneCode);

    boolean existsByZoneCode(String zoneCode);

    List<Zone> findByIsActive(Boolean isActive);

    Page<Zone> findByCity(String city, Pageable pageable);

    @Query("""
        SELECT z FROM Zone z
        WHERE (:city IS NULL OR LOWER(z.city) = LOWER(:city))
          AND (:isActive IS NULL OR z.isActive = :isActive)
          AND (:search IS NULL OR
               LOWER(z.zoneName) LIKE LOWER(CONCAT('%',:search,'%')) OR
               LOWER(z.zoneCode) LIKE LOWER(CONCAT('%',:search,'%')))
        ORDER BY z.zoneCode ASC
    """)
    Page<Zone> searchZones(
            @Param("city") String city,
            @Param("isActive") Boolean isActive,
            @Param("search") String search,
            Pageable pageable
    );

    @Modifying
    @Query("UPDATE Zone z SET z.isActive = :active WHERE z.id = :id")
    void updateActiveStatus(@Param("id") UUID id, @Param("active") Boolean active);
}
