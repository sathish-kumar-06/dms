package com.dms.driver.service;

import com.dms.driver.dto.request.*;
import com.dms.driver.dto.response.DriverResponse;
import com.dms.driver.entity.*;
import com.dms.driver.enums.*;
import com.dms.driver.exception.*;
import com.dms.driver.kafka.producer.DriverEventProducer;
import com.dms.driver.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DriverService Tests")
class DriverServiceTest {

    @Mock private DriverRepository driverRepository;
    @Mock private VendorRepository vendorRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private DriverLocationHistoryRepository locationHistoryRepository;
    @Mock private DriverDocumentRepository documentRepository;
    @Mock private DriverLocationStore locationStore;
    @Mock private DriverEventProducer eventProducer;

    @InjectMocks private DriverService driverService;

    private Driver buildDriver(AvailabilityStatus avail, DriverStatus status) {
        return Driver.builder()
                .id(UUID.randomUUID())
                .driverCode("DRV-001")
                .driverType(DriverType.OWN_DRIVER)
                .fullName("Mohammed Al-Hassan")
                .phone("+966501234567")
                .city("Riyadh")
                .availabilityStatus(avail)
                .driverStatus(status)
                .activeOrderCount(0)
                .maxConcurrentOrders(1)
                .totalDeliveries(50)
                .successfulDeliveries(48)
                .failedDeliveries(2)
                .avgRating(BigDecimal.valueOf(4.7))
                .ratingCount(45)
                .documents(new ArrayList<>())
                .build();
    }

    // ── createDriver ──────────────────────────────────────────────

    @Test
    @DisplayName("createDriver - valid request registers new driver")
    void createDriver_valid_succeeds() {
        CreateDriverRequest req = new CreateDriverRequest();
        req.setDriverCode("DRV-NEW");
        req.setFullName("Ahmed");
        req.setPhone("+966509999999");

        Driver saved = buildDriver(AvailabilityStatus.OFFLINE, DriverStatus.ACTIVE);
        saved.setDriverCode("DRV-NEW");

        when(driverRepository.existsByDriverCode("DRV-NEW")).thenReturn(false);
        when(driverRepository.existsByPhone("+966509999999")).thenReturn(false);
        when(driverRepository.save(any())).thenReturn(saved);
        doNothing().when(eventProducer).publishDriverCreated(any());

        DriverResponse response = driverService.createDriver(req, null);

        assertThat(response).isNotNull();
        assertThat(response.getDriverCode()).isEqualTo("DRV-NEW");
        verify(driverRepository).save(any(Driver.class));
        verify(eventProducer).publishDriverCreated(any());
    }

    @Test
    @DisplayName("createDriver - duplicate driverCode throws DuplicateDriverException")
    void createDriver_duplicateCode_throws() {
        CreateDriverRequest req = new CreateDriverRequest();
        req.setDriverCode("DRV-DUPE");
        req.setPhone("+966501111111");

        when(driverRepository.existsByDriverCode("DRV-DUPE")).thenReturn(true);

        assertThatThrownBy(() -> driverService.createDriver(req, null))
                .isInstanceOf(DuplicateDriverException.class)
                .hasMessageContaining("DRV-DUPE");
    }

    @Test
    @DisplayName("createDriver - duplicate phone throws DuplicateDriverException")
    void createDriver_duplicatePhone_throws() {
        CreateDriverRequest req = new CreateDriverRequest();
        req.setDriverCode("DRV-002");
        req.setPhone("+966501234567");

        when(driverRepository.existsByDriverCode("DRV-002")).thenReturn(false);
        when(driverRepository.existsByPhone("+966501234567")).thenReturn(true);

        assertThatThrownBy(() -> driverService.createDriver(req, null))
                .isInstanceOf(DuplicateDriverException.class)
                .hasMessageContaining("already registered");
    }

    // ── updateAvailability ────────────────────────────────────────

    @Test
    @DisplayName("updateAvailability - OFFLINE → ONLINE starts shift")
    void updateAvailability_goesOnline_startsShift() {
        Driver driver = buildDriver(AvailabilityStatus.OFFLINE, DriverStatus.ACTIVE);
        UUID driverId = driver.getId();

        when(driverRepository.findById(driverId)).thenReturn(Optional.of(driver));
        doNothing().when(driverRepository).updateAvailability(any(), any());
        when(driverRepository.save(any())).thenReturn(driver);
        doNothing().when(eventProducer).publishAvailabilityChanged(any(), any());

        UpdateAvailabilityRequest req = new UpdateAvailabilityRequest();
        req.setStatus(AvailabilityStatus.ONLINE);

        driverService.updateAvailability(driverId, req);

        verify(driverRepository).save(argThat(d -> d.getShiftStartAt() != null));
    }

    @Test
    @DisplayName("updateAvailability - SUSPENDED driver throws DriverNotActiveException")
    void updateAvailability_suspendedDriver_throws() {
        Driver driver = buildDriver(AvailabilityStatus.OFFLINE, DriverStatus.SUSPENDED);
        when(driverRepository.findById(driver.getId())).thenReturn(Optional.of(driver));

        UpdateAvailabilityRequest req = new UpdateAvailabilityRequest();
        req.setStatus(AvailabilityStatus.ONLINE);

        assertThatThrownBy(() -> driverService.updateAvailability(driver.getId(), req))
                .isInstanceOf(DriverNotActiveException.class);
    }

    // ── updateLocation ────────────────────────────────────────────

    @Test
    @DisplayName("updateLocation - persists to DB and updates Redis")
    void updateLocation_active_savesHistoryAndRedis() {
        Driver driver = buildDriver(AvailabilityStatus.ONLINE, DriverStatus.ACTIVE);
        when(driverRepository.findById(driver.getId())).thenReturn(Optional.of(driver));
        when(locationHistoryRepository.save(any())).thenReturn(new DriverLocationHistory());
        doNothing().when(eventProducer).publishLocationUpdate(any(), any());

        UpdateLocationRequest req = new UpdateLocationRequest();
        req.setLatitude(new BigDecimal("24.7136"));
        req.setLongitude(new BigDecimal("46.6753"));
        req.setSpeedKmh(new BigDecimal("45.0"));

        driverService.updateLocation(driver.getId(), req);

        verify(locationStore).updateLocation(eq(driver.getId()), any(), any(), any(), any(), isNull());
        verify(locationHistoryRepository).save(any(DriverLocationHistory.class));
        verify(eventProducer).publishLocationUpdate(any(), any());
    }

    // ── addRating ─────────────────────────────────────────────────

    @Test
    @DisplayName("addRating - valid rating persisted")
    void addRating_valid_persisted() {
        Driver driver = buildDriver(AvailabilityStatus.ONLINE, DriverStatus.ACTIVE);
        when(driverRepository.findById(driver.getId())).thenReturn(Optional.of(driver));
        doNothing().when(driverRepository).addRating(any(), anyDouble());

        driverService.addRating(driver.getId(), 4.5);

        verify(driverRepository).addRating(driver.getId(), 4.5);
    }

    @Test
    @DisplayName("addRating - out-of-range rating throws IllegalArgumentException")
    void addRating_outOfRange_throws() {
        Driver driver = buildDriver(AvailabilityStatus.ONLINE, DriverStatus.ACTIVE);
        when(driverRepository.findById(driver.getId())).thenReturn(Optional.of(driver));

        assertThatThrownBy(() -> driverService.addRating(driver.getId(), 6.0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ── isAvailable logic ─────────────────────────────────────────

    @Test
    @DisplayName("Driver.isAvailable - ONLINE active driver with capacity is available")
    void driver_isAvailable_returnsTrue() {
        Driver driver = buildDriver(AvailabilityStatus.ONLINE, DriverStatus.ACTIVE);
        assertThat(driver.isAvailable()).isTrue();
    }

    @Test
    @DisplayName("Driver.isAvailable - BUSY driver at capacity is not available")
    void driver_isAvailable_busy_returnsFalse() {
        Driver driver = buildDriver(AvailabilityStatus.BUSY, DriverStatus.ACTIVE);
        driver.setActiveOrderCount(1);
        driver.setMaxConcurrentOrders(1);
        assertThat(driver.isAvailable()).isFalse();
    }
}
