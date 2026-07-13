package com.dms.driver.controller;

import com.dms.driver.dto.request.*;
import com.dms.driver.dto.response.*;
import com.dms.driver.enums.*;
import com.dms.driver.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/vendors")
@RequiredArgsConstructor
@Tag(name = "Vendor Management")
@SecurityRequirement(name = "Bearer")
class VendorController {

    private final VendorService vendorService;

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Register a delivery vendor")
    public ResponseEntity<ApiResponse<VendorResponse>> createVendor(@Valid @RequestBody CreateVendorRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(vendorService.createVendor(req), "Vendor registered"));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get all active vendors")
    public ResponseEntity<ApiResponse<List<VendorResponse>>> getActiveVendors() {
        return ResponseEntity.ok(ApiResponse.ok(vendorService.getActiveVendors()));
    }

    @GetMapping("/{vendorId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get vendor by ID")
    public ResponseEntity<ApiResponse<VendorResponse>> getById(@PathVariable UUID vendorId) {
        return ResponseEntity.ok(ApiResponse.ok(vendorService.getById(vendorId)));
    }

    @PatchMapping("/{vendorId}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Update vendor status")
    public ResponseEntity<ApiResponse<Void>> updateStatus(
            @PathVariable UUID vendorId, @RequestParam VendorStatus status) {
        vendorService.updateVendorStatus(vendorId, status);
        return ResponseEntity.ok(ApiResponse.message("Vendor status updated"));
    }
}

@RestController
@RequestMapping("/vehicles")
@RequiredArgsConstructor
@Tag(name = "Vehicle Management")
@SecurityRequirement(name = "Bearer")
class VehicleController {

    private final VehicleService vehicleService;

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Register a vehicle")
    public ResponseEntity<ApiResponse<VehicleResponse>> createVehicle(@Valid @RequestBody CreateVehicleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(vehicleService.createVehicle(req), "Vehicle registered"));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Search vehicles")
    public ResponseEntity<ApiResponse<List<VehicleResponse>>> searchVehicles(
            @RequestParam(required = false) UUID vendorId,
            @RequestParam(required = false) VehicleType vehicleType,
            @RequestParam(required = false) VehicleStatus status,
            @RequestParam(required = false) Boolean hasRefrigeration,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                vehicleService.searchVehicles(vendorId, vehicleType, status,
                        hasRefrigeration, PageRequest.of(page, size))));
    }

    @GetMapping("/{vehicleId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get vehicle by ID")
    public ResponseEntity<ApiResponse<VehicleResponse>> getById(@PathVariable UUID vehicleId) {
        return ResponseEntity.ok(ApiResponse.ok(vehicleService.getById(vehicleId)));
    }

    @PatchMapping("/{vehicleId}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Update vehicle status")
    public ResponseEntity<ApiResponse<Void>> updateStatus(
            @PathVariable UUID vehicleId, @RequestParam VehicleStatus status) {
        vehicleService.updateVehicleStatus(vehicleId, status);
        return ResponseEntity.ok(ApiResponse.message("Vehicle status updated"));
    }

    @GetMapping("/expiring")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Get vehicles with expiring insurance/registration")
    public ResponseEntity<ApiResponse<List<VehicleResponse>>> getExpiring(
            @RequestParam(defaultValue = "30") int daysAhead) {
        return ResponseEntity.ok(ApiResponse.ok(vehicleService.getExpiringVehicles(daysAhead)));
    }
}
