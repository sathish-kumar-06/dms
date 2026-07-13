package com.dms.driver.service;

import com.dms.driver.dto.request.CreateVehicleRequest;
import com.dms.driver.dto.response.VehicleResponse;
import com.dms.driver.entity.*;
import com.dms.driver.enums.*;
import com.dms.driver.exception.*;
import com.dms.driver.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final VendorRepository vendorRepository;

    @Transactional
    public VehicleResponse createVehicle(CreateVehicleRequest req) {
        if (vehicleRepository.existsByPlateNumber(req.getPlateNumber())) {
            throw new DuplicateDriverException("Plate already registered: " + req.getPlateNumber());
        }
        Vendor vendor = null;
        if (req.getVendorId() != null) {
            vendor = vendorRepository.findById(req.getVendorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + req.getVendorId()));
        }
        Vehicle vehicle = Vehicle.builder()
                .vendor(vendor)
                .plateNumber(req.getPlateNumber().toUpperCase())
                .vehicleType(req.getVehicleType() != null ? req.getVehicleType() : VehicleType.MOTORCYCLE)
                .brand(req.getBrand())
                .model(req.getModel())
                .year(req.getYear())
                .color(req.getColor())
                .maxPayloadKg(req.getMaxPayloadKg())
                .hasRefrigeration(req.getHasRefrigeration() != null ? req.getHasRefrigeration() : false)
                .insuranceExpiry(req.getInsuranceExpiry())
                .registrationExpiry(req.getRegistrationExpiry())
                .build();
        vehicle = vehicleRepository.save(vehicle);
        log.info("Vehicle created: {}", vehicle.getPlateNumber());
        return VehicleResponse.from(vehicle);
    }

    @Transactional(readOnly = true)
    public Page<VehicleResponse> searchVehicles(UUID vendorId, VehicleType vehicleType,
                                                 VehicleStatus status, Boolean hasRefrigeration,
                                                 Pageable pageable) {
        return vehicleRepository.searchVehicles(vendorId, vehicleType, status, hasRefrigeration, pageable)
                .map(VehicleResponse::from);
    }

    @Transactional(readOnly = true)
    public VehicleResponse getById(UUID vehicleId) {
        return VehicleResponse.from(vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + vehicleId)));
    }

    @Transactional
    public void updateVehicleStatus(UUID vehicleId, VehicleStatus status) {
        vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + vehicleId));
        vehicleRepository.updateStatus(vehicleId, status);
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> getExpiringVehicles(int daysAhead) {
        LocalDate threshold = LocalDate.now().plusDays(daysAhead);
        return vehicleRepository.findVehiclesWithExpiringDocs(threshold)
                .stream().map(VehicleResponse::from).collect(Collectors.toList());
    }
}
