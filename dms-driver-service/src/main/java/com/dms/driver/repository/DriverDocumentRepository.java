package com.dms.driver.repository;

import com.dms.driver.entity.DriverDocument;
import com.dms.driver.enums.DocumentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface DriverDocumentRepository extends JpaRepository<DriverDocument, UUID> {

    List<DriverDocument> findByDriverId(UUID driverId);

    List<DriverDocument> findByDriverIdAndDocumentType(UUID driverId, DocumentType documentType);

    @Query("SELECT d FROM DriverDocument d WHERE d.expiryDate IS NOT NULL AND d.expiryDate < :threshold AND d.isVerified = true")
    List<DriverDocument> findExpiringDocuments(@Param("threshold") LocalDate threshold);

    @Modifying
    @Query("UPDATE DriverDocument d SET d.isVerified = true, d.verifiedBy = :verifiedBy, d.verifiedAt = CURRENT_TIMESTAMP WHERE d.id = :id")
    void markVerified(@Param("id") UUID id, @Param("verifiedBy") UUID verifiedBy);
}
