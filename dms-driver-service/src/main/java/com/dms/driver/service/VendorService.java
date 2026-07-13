package com.dms.driver.service;

import com.dms.driver.dto.request.*;
import com.dms.driver.dto.response.*;
import com.dms.driver.entity.*;
import com.dms.driver.enums.*;
import com.dms.driver.exception.*;
import com.dms.driver.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class VendorService {

    private final VendorRepository vendorRepository;

    @Transactional
    public VendorResponse createVendor(CreateVendorRequest req) {
        if (vendorRepository.existsByVendorCode(req.getVendorCode())) {
            throw new DuplicateDriverException("Vendor code already exists: " + req.getVendorCode());
        }
        Vendor vendor = Vendor.builder()
                .vendorCode(req.getVendorCode().toUpperCase())
                .vendorName(req.getVendorName())
                .vendorNameAr(req.getVendorNameAr())
                .contactName(req.getContactName())
                .contactPhone(req.getContactPhone())
                .contactEmail(req.getContactEmail())
                .contractStartDate(req.getContractStartDate())
                .contractEndDate(req.getContractEndDate())
                .baseRatePerKm(req.getBaseRatePerKm())
                .baseRatePerOrder(req.getBaseRatePerOrder())
                .build();
        vendor = vendorRepository.save(vendor);
        log.info("Vendor created: {}", vendor.getVendorCode());
        return VendorResponse.from(vendor);
    }

    @Transactional(readOnly = true)
    public List<VendorResponse> getActiveVendors() {
        return vendorRepository.findByIsActive(true)
                .stream().map(VendorResponse::from).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public VendorResponse getById(UUID vendorId) {
        return VendorResponse.from(vendorRepository.findById(vendorId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId)));
    }

    @Transactional
    public void updateVendorStatus(UUID vendorId, VendorStatus status) {
        Vendor vendor = vendorRepository.findById(vendorId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));
        vendor.setStatus(status);
        vendor.setIsActive(status == VendorStatus.ACTIVE);
        vendorRepository.save(vendor);
    }
}
