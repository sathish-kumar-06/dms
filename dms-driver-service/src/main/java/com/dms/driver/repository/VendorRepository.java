package com.dms.driver.repository;

import com.dms.driver.entity.Vendor;
import com.dms.driver.enums.VendorStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VendorRepository extends JpaRepository<Vendor, UUID> {
    Optional<Vendor> findByVendorCode(String vendorCode);
    boolean existsByVendorCode(String vendorCode);
    List<Vendor> findByStatus(VendorStatus status);
    List<Vendor> findByIsActive(Boolean isActive);
}
