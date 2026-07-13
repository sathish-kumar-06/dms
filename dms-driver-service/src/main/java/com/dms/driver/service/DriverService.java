package com.dms.driver.service;

import com.dms.driver.dto.request.*;
import com.dms.driver.dto.response.*;
import com.dms.driver.entity.*;
import com.dms.driver.enums.*;
import com.dms.driver.exception.*;
import com.dms.driver.kafka.producer.DriverEventProducer;
import com.dms.driver.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DriverService {

    private final DriverRepository driverRepository;
    private final VendorRepository vendorRepository;
    private final VehicleRepository vehicleRepository;
    private final DriverLocationHistoryRepository locationHistoryRepository;
    private final DriverDocumentRepository documentRepository;
    private final DriverLocationStore locationStore;
    private final DriverEventProducer eventProducer;

    // ── Create ────────────────────────────────────────────────────

    @Transactional
    public DriverResponse createDriver(CreateDriverRequest req, String createdBy) {
        if (driverRepository.existsByDriverCode(req.getDriverCode())) {
            throw new DuplicateDriverException("Driver code already exists: " + req.getDriverCode());
        }
        if (driverRepository.existsByPhone(req.getPhone())) {
            throw new DuplicateDriverException("Phone already registered: " + req.getPhone());
        }

        Vendor vendor = null;
        if (req.getVendorId() != null) {
            vendor = vendorRepository.findById(req.getVendorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + req.getVendorId()));
        }

        Vehicle vehicle = null;
        if (req.getDefaultVehicleId() != null) {
            vehicle = vehicleRepository.findById(req.getDefaultVehicleId())
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + req.getDefaultVehicleId()));
        }

        Driver driver = Driver.builder()
                .userId(req.getUserId())
                .vendor(vendor)
                .driverCode(req.getDriverCode().toUpperCase())
                .driverType(vendor != null ? DriverType.VENDOR_DRIVER : DriverType.OWN_DRIVER)
                .fullName(req.getFullName())
                .fullNameAr(req.getFullNameAr())
                .phone(req.getPhone())
                .phoneAlt(req.getPhoneAlt())
                .email(req.getEmail())
                .nationalId(req.getNationalId())
                .dateOfBirth(req.getDateOfBirth())
                .licenseNumber(req.getLicenseNumber())
                .licenseExpiry(req.getLicenseExpiry())
                .licenseType(req.getLicenseType())
                .iqamaNumber(req.getIqamaNumber())
                .iqamaExpiry(req.getIqamaExpiry())
                .defaultVehicle(vehicle)
                .defaultZoneId(req.getDefaultZoneId())
                .city(req.getCity())
                .maxConcurrentOrders(req.getMaxConcurrentOrders() != null ? req.getMaxConcurrentOrders() : 1)
                .createdBy(createdBy != null ? UUID.fromString(createdBy) : null)
                .build();

        driver = driverRepository.save(driver);
        eventProducer.publishDriverCreated(driver);
        log.info("Driver created: {}", driver.getDriverCode());
        return DriverResponse.from(driver);
    }

    // ── Queries ───────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public DriverResponse getById(UUID driverId) {
        return DriverResponse.from(findDriver(driverId));
    }

    @Transactional(readOnly = true)
    public DriverResponse getByCode(String driverCode) {
        return DriverResponse.from(driverRepository.findByDriverCode(driverCode)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverCode)));
    }

    @Transactional(readOnly = true)
    public Page<DriverResponse> searchDrivers(UUID vendorId, DriverType driverType,
                                               DriverStatus driverStatus, AvailabilityStatus availabilityStatus,
                                               String city, String search, Pageable pageable) {
        return driverRepository.searchDrivers(vendorId, driverType, driverStatus,
                availabilityStatus, city, search, pageable).map(DriverResponse::from);
    }

    @Transactional(readOnly = true)
    public List<DriverResponse> getAvailableDrivers(String city, DriverType driverType) {
        return driverRepository.findAvailableDrivers(city, driverType)
                .stream().map(DriverResponse::from).collect(Collectors.toList());
    }

    // ── Update ────────────────────────────────────────────────────

    @Transactional
    public DriverResponse updateDriver(UUID driverId, UpdateDriverRequest req) {
        Driver driver = findDriver(driverId);

        if (StringUtils.hasText(req.getFullName()))    driver.setFullName(req.getFullName());
        if (StringUtils.hasText(req.getFullNameAr()))  driver.setFullNameAr(req.getFullNameAr());
        if (StringUtils.hasText(req.getPhoneAlt()))    driver.setPhoneAlt(req.getPhoneAlt());
        if (StringUtils.hasText(req.getEmail()))       driver.setEmail(req.getEmail());
        if (StringUtils.hasText(req.getLicenseNumber())) driver.setLicenseNumber(req.getLicenseNumber());
        if (req.getLicenseExpiry() != null)            driver.setLicenseExpiry(req.getLicenseExpiry());
        if (StringUtils.hasText(req.getIqamaNumber())) driver.setIqamaNumber(req.getIqamaNumber());
        if (req.getIqamaExpiry() != null)              driver.setIqamaExpiry(req.getIqamaExpiry());
        if (req.getDefaultZoneId() != null)            driver.setDefaultZoneId(req.getDefaultZoneId());
        if (StringUtils.hasText(req.getCity()))        driver.setCity(req.getCity());
        if (req.getMaxConcurrentOrders() != null)      driver.setMaxConcurrentOrders(req.getMaxConcurrentOrders());

        if (req.getDefaultVehicleId() != null) {
            Vehicle v = vehicleRepository.findById(req.getDefaultVehicleId())
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
            driver.setDefaultVehicle(v);
        }

        driver = driverRepository.save(driver);
        log.info("Driver updated: {}", driver.getDriverCode());
        return DriverResponse.from(driver);
    }

    @Transactional
    public DriverResponse updateDriverStatus(UUID driverId, DriverStatus status) {
        Driver driver = findDriver(driverId);
        driver.setDriverStatus(status);
        if (status != DriverStatus.ACTIVE) {
            driver.setAvailabilityStatus(AvailabilityStatus.OFFLINE);
            locationStore.removeLocation(driverId);
        }
        driver = driverRepository.save(driver);
        eventProducer.publishDriverStatusChanged(driver);
        return DriverResponse.from(driver);
    }

    // ── Availability ──────────────────────────────────────────────

    @Transactional
    public DriverResponse updateAvailability(UUID driverId, UpdateAvailabilityRequest req) {
        Driver driver = findDriver(driverId);

        if (driver.getDriverStatus() != DriverStatus.ACTIVE) {
            throw new DriverNotActiveException("Driver is not active: " + driver.getDriverStatus());
        }

        AvailabilityStatus previous = driver.getAvailabilityStatus();
        driverRepository.updateAvailability(driverId, req.getStatus());

        // Start shift when going ONLINE for the first time
        Driver updated = findDriver(driverId);
        if (req.getStatus() == AvailabilityStatus.ONLINE && previous == AvailabilityStatus.OFFLINE) {
            updated.setShiftStartAt(LocalDateTime.now());
            updated.setShiftEndAt(null);
            driverRepository.save(updated);
        }
        if (req.getStatus() == AvailabilityStatus.OFFLINE) {
            updated.setShiftEndAt(LocalDateTime.now());
            driverRepository.save(updated);
            locationStore.removeLocation(driverId);
        }

        eventProducer.publishAvailabilityChanged(updated, previous);
        log.info("Driver {} availability: {} → {}", updated.getDriverCode(), previous, req.getStatus());
        return DriverResponse.from(findDriver(driverId));
    }

    // ── Location ──────────────────────────────────────────────────

    @Transactional
    public void updateLocation(UUID driverId, UpdateLocationRequest req) {
        Driver driver = findDriver(driverId);

        if (driver.getDriverStatus() != DriverStatus.ACTIVE) {
            throw new DriverNotActiveException("Driver is not active");
        }

        // 1. Write live snapshot to Redis
        locationStore.updateLocation(driverId, req.getLatitude(), req.getLongitude(),
                req.getSpeedKmh(), req.getHeading(), req.getOrderId());

        // 2. Persist to DB history
        DriverLocationHistory history = DriverLocationHistory.builder()
                .driver(driver)
                .orderId(req.getOrderId())
                .latitude(req.getLatitude())
                .longitude(req.getLongitude())
                .accuracyM(req.getAccuracyM())
                .speedKmh(req.getSpeedKmh())
                .heading(req.getHeading())
                .build();
        locationHistoryRepository.save(history);

        // 3. Publish to Kafka — Tracking Service picks this up for ETA
        eventProducer.publishLocationUpdate(driver, req);
    }

    @Transactional(readOnly = true)
    public LiveLocationResponse getLiveLocation(UUID driverId) {
        Driver driver = findDriver(driverId);
        Optional<DriverLocationStore.LiveLocation> loc = locationStore.getLocation(driverId);

        return LiveLocationResponse.builder()
                .driverId(driverId)
                .driverCode(driver.getDriverCode())
                .driverName(driver.getFullName())
                .latitude(loc.map(DriverLocationStore.LiveLocation::getLatitude).orElse(null))
                .longitude(loc.map(DriverLocationStore.LiveLocation::getLongitude).orElse(null))
                .speedKmh(loc.map(DriverLocationStore.LiveLocation::getSpeedKmh).orElse(null))
                .heading(loc.map(DriverLocationStore.LiveLocation::getHeading).orElse(null))
                .orderId(loc.flatMap(l -> {
                    try { return l.getOrderId() != null ? Optional.of(UUID.fromString(l.getOrderId())) : Optional.empty(); }
                    catch (Exception e) { return Optional.empty(); }
                }).orElse(null))
                .updatedAt(loc.map(DriverLocationStore.LiveLocation::getUpdatedAt).orElse(null))
                .isOnline(loc.isPresent())
                .build();
    }

    // ── Order outcomes (called from Kafka consumer) ───────────────

    @Transactional
    public void recordDeliveryOutcome(UUID driverId, boolean success) {
        driverRepository.recordDeliveryOutcome(driverId, success ? 1 : 0, success ? 0 : 1);
        log.debug("Driver {} delivery outcome recorded: {}", driverId, success ? "SUCCESS" : "FAIL");
    }

    @Transactional
    public void onOrderAssigned(UUID driverId, UUID orderId) {
        Driver driver = findDriver(driverId);
        driver.setCurrentOrderId(orderId);
        driver.setAvailabilityStatus(AvailabilityStatus.BUSY);
        driverRepository.save(driver);
        driverRepository.adjustActiveOrderCount(driverId, 1);
    }

    @Transactional
    public void onOrderCompleted(UUID driverId, boolean success) {
        recordDeliveryOutcome(driverId, success);
        Driver driver = findDriver(driverId);
        driver.setCurrentOrderId(null);
        if (driver.getActiveOrderCount() <= 1) {
            driver.setAvailabilityStatus(AvailabilityStatus.ONLINE);
        }
        driverRepository.save(driver);
    }

    // ── Rating ────────────────────────────────────────────────────

    @Transactional
    public void addRating(UUID driverId, double rating) {
        findDriver(driverId);
        if (rating < 1.0 || rating > 5.0) throw new IllegalArgumentException("Rating must be 1.0–5.0");
        driverRepository.addRating(driverId, rating);
    }

    // ── Helpers ───────────────────────────────────────────────────

    private Driver findDriver(UUID driverId) {
        return driverRepository.findById(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverId));
    }
}
