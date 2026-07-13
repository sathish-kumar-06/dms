package com.dms.oms.controller;

import com.dms.oms.dto.request.OmsOrderCancelRequest;
import com.dms.oms.dto.request.OmsOrderRequest;
import com.dms.oms.dto.response.ApiResponse;
import com.dms.oms.dto.response.OmsAckResponse;
import com.dms.oms.service.OmsInboundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/oms-bridge/inbound")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "OMS Inbound", description = "Endpoints called by OMS to push orders into DMS")
public class OmsInboundController {

    private final OmsInboundService inboundService;

    /**
     * OMS calls this when a new order + invoice is ready for delivery.
     * Secured by API key (X-Api-Key header), NOT by JWT.
     */
    @PostMapping("/order")
    @Operation(summary = "Receive new order from OMS")
    public ResponseEntity<ApiResponse<OmsAckResponse>> receiveOrder(
            @Valid @RequestBody OmsOrderRequest request,
            HttpServletRequest httpRequest
    ) {
        String sourceIp = extractClientIp(httpRequest);
        log.info("Inbound order from OMS: omsOrderId={}, store={}, ip={}",
                request.getOmsOrderId(), request.getStoreCode(), sourceIp);

        OmsAckResponse ack = inboundService.receiveOrder(request, sourceIp);

        HttpStatus status = "DUPLICATE".equals(ack.getStatus())
                ? HttpStatus.OK : HttpStatus.ACCEPTED;

        return ResponseEntity.status(status)
                .body(ApiResponse.ok(ack, ack.getMessage()));
    }

    /**
     * OMS calls this to cancel an order before it is picked up.
     */
    @PostMapping("/order/cancel")
    @Operation(summary = "Cancel an existing order")
    public ResponseEntity<ApiResponse<Void>> cancelOrder(
            @Valid @RequestBody OmsOrderCancelRequest request
    ) {
        log.info("Cancel request from OMS: omsOrderId={}", request.getOmsOrderId());
        inboundService.cancelOrder(request);
        return ResponseEntity.ok(
                ApiResponse.message("Cancellation request received for order: "
                        + request.getOmsOrderId()));
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
