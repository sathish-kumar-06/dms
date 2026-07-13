package com.dms.store.controller;

import com.dms.store.dto.request.CreateZoneRequest;
import com.dms.store.dto.response.*;
import com.dms.store.service.ZoneService;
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
@RequestMapping("/zones")
@RequiredArgsConstructor
@Tag(name = "Zone Management", description = "Manage delivery zones")
@SecurityRequirement(name = "Bearer")
public class ZoneController {

    private final ZoneService zoneService;

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Create a new delivery zone")
    public ResponseEntity<ApiResponse<ZoneResponse>> createZone(
            @Valid @RequestBody CreateZoneRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(zoneService.createZone(request), "Zone created"));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Search zones")
    public ResponseEntity<ApiResponse<List<ZoneResponse>>> searchZones(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        Page<ZoneResponse> zones = zoneService.searchZones(
                city, isActive, search, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.ok(zones));
    }

    @GetMapping("/active")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get all active zones (cached)")
    public ResponseEntity<ApiResponse<List<ZoneResponse>>> getActiveZones() {
        return ResponseEntity.ok(ApiResponse.ok(zoneService.getAllActiveZones()));
    }

    @GetMapping("/{zoneId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get zone by ID")
    public ResponseEntity<ApiResponse<ZoneResponse>> getZoneById(@PathVariable UUID zoneId) {
        return ResponseEntity.ok(ApiResponse.ok(zoneService.getZoneById(zoneId)));
    }

    @GetMapping("/code/{zoneCode}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get zone by code")
    public ResponseEntity<ApiResponse<ZoneResponse>> getZoneByCode(@PathVariable String zoneCode) {
        return ResponseEntity.ok(ApiResponse.ok(zoneService.getZoneByCode(zoneCode)));
    }

    @PatchMapping("/{zoneId}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Activate or deactivate a zone")
    public ResponseEntity<ApiResponse<Void>> setZoneActive(
            @PathVariable UUID zoneId,
            @RequestParam boolean isActive
    ) {
        zoneService.setZoneActive(zoneId, isActive);
        return ResponseEntity.ok(ApiResponse.message(
                "Zone " + (isActive ? "activated" : "deactivated")));
    }
}
