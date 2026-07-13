package com.dms.store.repository;

import com.dms.store.entity.StoreUser;
import com.dms.store.enums.StoreUserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface StoreUserRepository extends JpaRepository<StoreUser, UUID> {

    List<StoreUser> findByStoreId(UUID storeId);

    List<StoreUser> findByStoreIdAndIsActive(UUID storeId, Boolean isActive);

    List<StoreUser> findByUserId(UUID userId);

    Optional<StoreUser> findByStoreIdAndUserId(UUID storeId, UUID userId);

    boolean existsByStoreIdAndUserId(UUID storeId, UUID userId);

    List<StoreUser> findByStoreIdAndRole(UUID storeId, StoreUserRole role);

    @Modifying
    @Query("UPDATE StoreUser su SET su.isActive = :active WHERE su.store.id = :storeId AND su.userId = :userId")
    void updateActiveStatus(@Param("storeId") UUID storeId,
                            @Param("userId")  UUID userId,
                            @Param("active")  Boolean active);

    @Modifying
    @Query("DELETE FROM StoreUser su WHERE su.store.id = :storeId AND su.userId = :userId")
    void removeAssignment(@Param("storeId") UUID storeId, @Param("userId") UUID userId);
}
