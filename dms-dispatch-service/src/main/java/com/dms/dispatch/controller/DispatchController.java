package com.dms.dispatch.controller;

import com.dms.dispatch.dto.request.*;
import com.dms.dispatch.dto.response.*;
import com.dms.dispatch.enums.DispatchStatus;
import com.dms.dispatch.service.DispatchService;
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
@RequestMapping("/dispatch")
@RequiredArgsConstructor
@Tag(name = "Dispatch", description = "Driver matching, offer management and assignment")
@SecurityRequirement(name = "Bearer")
public class DispatchController {

    private final DispatchService dispatchService;

    // ── Queries ───────────────────────────────────────────────────

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Search dispatch attempts")
    public ResponseEntity<ApiResponse<List<DispatchAttemptResponse>>> search(
            @RequestParam(required = false) DispatchStatus status,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                dispatchService.search(status, city, from, PageRequest.of(page, size))));
    }

    @GetMapping("/{attemptId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Get dispatch attempt detail with full offer history")
    public ResponseEntity<ApiResponse<DispatchAttemptResponse>> getById(@PathVariable UUID attemptId) {
        return ResponseEntity.ok(ApiResponse.ok(dispatchService.getById(attemptId)));
    }

    // ── Manual assignment ─────────────────────────────────────────

    @PostMapping("/{attemptId}/assign")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Manually assign a driver to a dispatch attempt")
    public ResponseEntity<ApiResponse<DispatchAttemptResponse>> manualAssign(
            @PathVariable UUID attemptId,
            @Valid @RequestBody ManualAssignRequest req,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                dispatchService.manualAssign(attemptId, req, (String) auth.getPrincipal()),
                "Driver manually assigned"));
    }

    // ── Driver offer responses ────────────────────────────────────

    @PostMapping("/{attemptId}/respond")
    @PreAuthorize("hasAnyRole('DRIVER','SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Driver accepts or rejects a dispatch offer")
    public ResponseEntity<ApiResponse<Void>> respondToOffer(
            @PathVariable UUID attemptId,
            @Valid @RequestBody DriverOfferResponseRequest req
    ) {
        if (Boolean.TRUE.equals(req.getAccepted())) {
            dispatchService.handleDriverAccepted(attemptId, req.getDriverId());
            return ResponseEntity.ok(ApiResponse.message("Offer accepted — driver assigned"));
        } else {
            dispatchService.handleDriverRejected(attemptId, req.getDriverId(), req.getRejectionReason());
            return ResponseEntity.ok(ApiResponse.message("Offer rejected — trying next driver"));
        }
    }

    // ── Retry / re-dispatch ───────────────────────────────────────

    @PostMapping("/{attemptId}/retry")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Manually trigger next dispatch round for a stuck attempt")
    public ResponseEntity<ApiResponse<Void>> retryDispatch(@PathVariable UUID attemptId) {
        DispatchAttemptResponse attempt = dispatchService.getById(attemptId);
        if (attempt.getStatus().isTerminal()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("TERMINAL", "Attempt is already terminal"));
        }
        dispatchService.processExpiredOffers();
        return ResponseEntity.ok(ApiResponse.message("Retry triggered"));
    }
}
