package com.dms.driver.controller;

import com.dms.driver.dto.request.*;
import com.dms.driver.dto.response.*;
import com.dms.driver.enums.*;
import com.dms.driver.service.DriverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/drivers")
@RequiredArgsConstructor
@Tag(name = "Driver Management")
@SecurityRequirement(name = "Bearer")
public class DriverController {

    private final DriverService driverService;

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Register a new driver")
    public ResponseEntity<ApiResponse<DriverResponse>> createDriver(
            @Valid @RequestBody CreateDriverRequest req, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(driverService.createDriver(req, (String) auth.getPrincipal()), "Driver registered"));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Search drivers")
    public ResponseEntity<ApiResponse<List<DriverResponse>>> searchDrivers(
            @RequestParam(required = false) UUID vendorId,
            @RequestParam(required = false) DriverType driverType,
            @RequestParam(required = false) DriverStatus driverStatus,
            @RequestParam(required = false) AvailabilityStatus availabilityStatus,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                driverService.searchDrivers(vendorId, driverType, driverStatus,
                        availabilityStatus, city, search, PageRequest.of(page, size))));
    }

    @GetMapping("/available")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Get available drivers for dispatch in a city")
    public ResponseEntity<ApiResponse<List<DriverResponse>>> getAvailableDrivers(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) DriverType driverType
    ) {
        return ResponseEntity.ok(ApiResponse.ok(driverService.getAvailableDrivers(city, driverType)));
    }

    @GetMapping("/{driverId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get driver by ID")
    public ResponseEntity<ApiResponse<DriverResponse>> getById(@PathVariable UUID driverId) {
        return ResponseEntity.ok(ApiResponse.ok(driverService.getById(driverId)));
    }

    @GetMapping("/code/{driverCode}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get driver by code")
    public ResponseEntity<ApiResponse<DriverResponse>> getByCode(@PathVariable String driverCode) {
        return ResponseEntity.ok(ApiResponse.ok(driverService.getByCode(driverCode)));
    }

    @PutMapping("/{driverId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Update driver profile")
    public ResponseEntity<ApiResponse<DriverResponse>> updateDriver(
            @PathVariable UUID driverId,
            @Valid @RequestBody UpdateDriverRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(driverService.updateDriver(driverId, req), "Driver updated"));
    }

    @PatchMapping("/{driverId}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Change driver status (ACTIVE/SUSPENDED etc.)")
    public ResponseEntity<ApiResponse<DriverResponse>> updateStatus(
            @PathVariable UUID driverId,
            @RequestParam DriverStatus status) {
        return ResponseEntity.ok(ApiResponse.ok(driverService.updateDriverStatus(driverId, status)));
    }

    // ── Availability (driver self-manages or dispatcher) ──────────

    @PatchMapping("/{driverId}/availability")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER','DRIVER')")
    @Operation(summary = "Set driver availability (ONLINE/OFFLINE/BUSY/ON_BREAK)")
    public ResponseEntity<ApiResponse<DriverResponse>> updateAvailability(
            @PathVariable UUID driverId,
            @Valid @RequestBody UpdateAvailabilityRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(
                driverService.updateAvailability(driverId, req),
                "Availability updated to " + req.getStatus()));
    }

    // ── Location ──────────────────────────────────────────────────

    @PutMapping("/{driverId}/location")
    @PreAuthorize("hasAnyRole('DRIVER','SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Push live GPS location ping from driver app")
    public ResponseEntity<ApiResponse<Void>> updateLocation(
            @PathVariable UUID driverId,
            @Valid @RequestBody UpdateLocationRequest req) {
        driverService.updateLocation(driverId, req);
        return ResponseEntity.ok(ApiResponse.message("Location updated"));
    }

    @GetMapping("/{driverId}/location")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Get driver's current live location from Redis")
    public ResponseEntity<ApiResponse<LiveLocationResponse>> getLiveLocation(@PathVariable UUID driverId) {
        return ResponseEntity.ok(ApiResponse.ok(driverService.getLiveLocation(driverId)));
    }

    // ── Rating ────────────────────────────────────────────────────

    @PostMapping("/{driverId}/rating")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Submit a delivery rating for a driver (1.0–5.0)")
    public ResponseEntity<ApiResponse<Void>> addRating(
            @PathVariable UUID driverId,
            @RequestParam double rating) {
        driverService.addRating(driverId, rating);
        return ResponseEntity.ok(ApiResponse.message("Rating submitted"));
    }
}
