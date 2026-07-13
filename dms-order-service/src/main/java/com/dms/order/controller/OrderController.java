package com.dms.order.controller;

import com.dms.order.dto.request.*;
import com.dms.order.dto.response.*;
import com.dms.order.enums.*;
import com.dms.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Delivery order lifecycle management")
@SecurityRequirement(name = "Bearer")
public class OrderController {

    private final OrderService orderService;

    // ── Queries ───────────────────────────────────────────────────

    @GetMapping
    @Operation(summary = "Search orders with filters")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER','STORE_MANAGER','FINANCE')")
    public ResponseEntity<ApiResponse<List<OrderSummaryResponse>>> searchOrders(
            @RequestParam(required = false) UUID storeId,
            @RequestParam(required = false) UUID driverId,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) OrderType orderType,
            @RequestParam(required = false) PaymentType paymentType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.searchOrders(storeId, driverId, status, orderType,
                        paymentType, from, to, search, pageable)));
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Get full order details by ID")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<OrderResponse>> getOrderById(@PathVariable UUID orderId) {
        return ResponseEntity.ok(ApiResponse.ok(orderService.getOrderById(orderId)));
    }

    @GetMapping("/tracking/{trackingCode}")
    @Operation(summary = "Get order by tracking code (public-friendly)")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<OrderResponse>> getByTracking(@PathVariable String trackingCode) {
        return ResponseEntity.ok(ApiResponse.ok(orderService.getOrderByTracking(trackingCode)));
    }

    @GetMapping("/oms/{omsOrderId}")
    @Operation(summary = "Get order by OMS order ID")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    public ResponseEntity<ApiResponse<OrderResponse>> getByOmsId(@PathVariable String omsOrderId) {
        return ResponseEntity.ok(ApiResponse.ok(orderService.getOrderByOmsId(omsOrderId)));
    }

    @GetMapping("/{orderId}/history")
    @Operation(summary = "Get full status history for an order")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<StatusHistoryResponse>>> getStatusHistory(
            @PathVariable UUID orderId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(orderService.getStatusHistory(orderId)));
    }

    // ── Status Transitions ────────────────────────────────────────

    @PatchMapping("/{orderId}/status")
    @Operation(summary = "Update order status (validates state machine)")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER','STORE_MANAGER','STORE_STAFF','DRIVER')")
    public ResponseEntity<ApiResponse<OrderResponse>> updateStatus(
            @PathVariable UUID orderId,
            @Valid @RequestBody UpdateStatusRequest request,
            Authentication auth
    ) {
        String actorId   = (String) auth.getPrincipal();
        String actorRole = auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.updateStatus(orderId, request, actorId, actorRole),
                "Status updated to " + request.getStatus()));
    }

    @PatchMapping("/{orderId}/package-ready")
    @Operation(summary = "Store staff marks package as ready for pickup")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','STORE_MANAGER','STORE_STAFF')")
    public ResponseEntity<ApiResponse<OrderResponse>> markPackageReady(
            @PathVariable UUID orderId,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.markPackageReady(orderId, (String) auth.getPrincipal()),
                "Package marked ready"));
    }

    @PatchMapping("/{orderId}/assign-driver")
    @Operation(summary = "Assign a driver to an order")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    public ResponseEntity<ApiResponse<OrderResponse>> assignDriver(
            @PathVariable UUID orderId,
            @Valid @RequestBody AssignDriverRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.assignDriver(orderId, request, (String) auth.getPrincipal()),
                "Driver assigned"));
    }

    @PatchMapping("/{orderId}/cancel")
    @Operation(summary = "Cancel an order")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    public ResponseEntity<ApiResponse<OrderResponse>> cancelOrder(
            @PathVariable UUID orderId,
            @Valid @RequestBody CancelOrderRequest request,
            Authentication auth
    ) {
        String actorId   = (String) auth.getPrincipal();
        String actorRole = auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.cancelOrder(orderId, request, actorId, actorRole),
                "Order cancelled"));
    }

    @PatchMapping("/{orderId}/reschedule")
    @Operation(summary = "Reschedule a failed delivery")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    public ResponseEntity<ApiResponse<OrderResponse>> rescheduleOrder(
            @PathVariable UUID orderId,
            @Valid @RequestBody RescheduleRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.rescheduleOrder(orderId, request, (String) auth.getPrincipal()),
                "Order rescheduled"));
    }

    @PostMapping("/{orderId}/retry")
    @Operation(summary = "Retry a failed delivery (auto-dispatches again)")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    public ResponseEntity<ApiResponse<OrderResponse>> retryDelivery(
            @PathVariable UUID orderId,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.retryDelivery(orderId, (String) auth.getPrincipal()),
                "Retry initiated"));
    }
}
