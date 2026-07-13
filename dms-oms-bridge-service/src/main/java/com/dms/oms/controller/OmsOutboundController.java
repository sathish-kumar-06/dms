package com.dms.oms.controller;

import com.dms.oms.dto.response.ApiResponse;
import com.dms.oms.dto.response.CallbackResponse;
import com.dms.oms.service.OmsCallbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/oms-bridge/outbound/callbacks")
@RequiredArgsConstructor
@Tag(name = "OMS Outbound Callbacks", description = "Monitor and manage outbound status callbacks to OMS")
@SecurityRequirement(name = "Bearer")
public class OmsOutboundController {

    private final OmsCallbackService callbackService;

    @GetMapping("/pending")
    @Operation(summary = "Get all pending (undelivered) callbacks")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'DISPATCHER')")
    public ResponseEntity<ApiResponse<List<CallbackResponse>>> getPendingCallbacks(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Page<CallbackResponse> result = callbackService.getPendingCallbacks(
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt")));
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/logs")
    @Operation(summary = "Get full callback history for an OMS order")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'DISPATCHER')")
    public ResponseEntity<ApiResponse<List<CallbackResponse>>> getCallbackLogs(
            @RequestParam String omsOrderId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Page<CallbackResponse> result = callbackService.getCallbackLogs(
                omsOrderId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @PostMapping("/{callbackId}/retry")
    @Operation(summary = "Manually trigger a retry for a specific failed callback")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<Void>> retryCallback(
            @PathVariable UUID callbackId
    ) {
        callbackService.retryCallback(callbackId);
        return ResponseEntity.ok(ApiResponse.message("Callback retry triggered"));
    }
}
