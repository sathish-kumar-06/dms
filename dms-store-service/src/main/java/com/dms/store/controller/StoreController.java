package com.dms.store.controller;

import com.dms.store.dto.request.*;
import com.dms.store.dto.response.*;
import com.dms.store.enums.*;
import com.dms.store.service.StoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/stores")
@RequiredArgsConstructor
@Tag(name = "Store Management", description = "Create and manage store locations")
@SecurityRequirement(name = "Bearer")
public class StoreController {

    private final StoreService storeService;

    @PostMapping
    @Operation(summary = "Create a new store")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<StoreResponse>> createStore(
            @Valid @RequestBody CreateStoreRequest request,
            @AuthenticationPrincipal String createdBy
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(
                        storeService.createStore(request, createdBy), "Store created successfully"));
    }

    @GetMapping
    @Operation(summary = "Search and filter stores")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER','STORE_MANAGER','STORE_STAFF')")
    public ResponseEntity<ApiResponse<List<StoreResponse>>> searchStores(
            @RequestParam(required = false) UUID zoneId,
            @RequestParam(required = false) StoreStatus status,
            @RequestParam(required = false) StoreType storeType,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "storeName,asc") String sort
    ) {
        String[] s = sort.split(",");
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(s.length > 1 && "desc".equalsIgnoreCase(s[1])
                        ? Sort.Direction.DESC : Sort.Direction.ASC, s[0]));
        return ResponseEntity.ok(ApiResponse.ok(
                storeService.searchStores(zoneId, status, storeType, city, search, pageable)));
    }

    @GetMapping("/nearby")
    @Operation(summary = "Find active stores near a GPS coordinate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<StoreResponse>>> findNearby(
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam(defaultValue = "10") double radiusKm
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                storeService.findNearbyStores(latitude, longitude, radiusKm)));
    }

    @GetMapping("/{storeId}")
    @Operation(summary = "Get store by ID")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<StoreResponse>> getStoreById(@PathVariable UUID storeId) {
        return ResponseEntity.ok(ApiResponse.ok(storeService.getStoreById(storeId)));
    }

    @GetMapping("/code/{storeCode}")
    @Operation(summary = "Get store by store code")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<StoreResponse>> getStoreByCode(@PathVariable String storeCode) {
        return ResponseEntity.ok(ApiResponse.ok(storeService.getStoreByCode(storeCode)));
    }

    @PutMapping("/{storeId}")
    @Operation(summary = "Update store details")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<StoreResponse>> updateStore(
            @PathVariable UUID storeId,
            @Valid @RequestBody UpdateStoreRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                storeService.updateStore(storeId, request), "Store updated successfully"));
    }

    @PatchMapping("/{storeId}/status")
    @Operation(summary = "Change store status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Void>> updateStatus(
            @PathVariable UUID storeId,
            @RequestParam StoreStatus status
    ) {
        storeService.updateStoreStatus(storeId, status);
        return ResponseEntity.ok(ApiResponse.message("Store status updated to " + status));
    }

    // ── Staff Management ──────────────────────────────────────────

    @PostMapping("/{storeId}/staff")
    @Operation(summary = "Assign a user to a store")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<StoreUserResponse>> assignUser(
            @PathVariable UUID storeId,
            @Valid @RequestBody AssignStoreUserRequest request,
            @AuthenticationPrincipal String assignedBy
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(
                        storeService.assignUser(storeId, request, assignedBy),
                        "User assigned to store successfully"));
    }

    @DeleteMapping("/{storeId}/staff/{userId}")
    @Operation(summary = "Remove a user from a store")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Void>> removeUser(
            @PathVariable UUID storeId,
            @PathVariable UUID userId
    ) {
        storeService.removeUser(storeId, userId);
        return ResponseEntity.ok(ApiResponse.message("User removed from store"));
    }

    @GetMapping("/{storeId}/staff")
    @Operation(summary = "Get all active staff for a store")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','STORE_MANAGER')")
    public ResponseEntity<ApiResponse<List<StoreUserResponse>>> getStoreStaff(
            @PathVariable UUID storeId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(storeService.getStoreStaff(storeId)));
    }

    @GetMapping("/my-stores")
    @Operation(summary = "Get all stores the current user is assigned to")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<StoreUserResponse>>> getMyStores(
            @AuthenticationPrincipal String userId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                storeService.getUserStores(UUID.fromString(userId))));
    }
}
