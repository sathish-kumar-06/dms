package com.dms.finance.controller;

import com.dms.finance.dto.request.*;
import com.dms.finance.dto.response.*;
import com.dms.finance.entity.*;
import com.dms.finance.enums.*;
import com.dms.finance.service.FinanceService;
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

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
@SecurityRequirement(name = "Bearer")
@Tag(name = "Finance", description = "COD, ledger, payouts, invoices, reconciliation")
public class FinanceController {

    private final FinanceService financeService;

    // ── Order financials ──────────────────────────────────────────

    @GetMapping("/finance/orders/{orderId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','FINANCE','DISPATCHER')")
    @Operation(summary = "Get financial record for an order")
    public ResponseEntity<ApiResponse<OrderFinancialResponse>> getByOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(ApiResponse.ok(financeService.getByOrderId(orderId)));
    }

    @GetMapping("/finance/orders")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','FINANCE')")
    @Operation(summary = "Search order financials")
    public ResponseEntity<ApiResponse<List<OrderFinancialResponse>>> search(
            @RequestParam(required = false) UUID storeId,
            @RequestParam(required = false) UUID driverId,
            @RequestParam(required = false) CodStatus codStatus,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.paged(
                financeService.search(storeId, driverId, codStatus, from, to, PageRequest.of(page, size))));
    }

    // ── Summary dashboard ─────────────────────────────────────────

    @GetMapping("/finance/summary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','FINANCE')")
    @Operation(summary = "Financial summary totals for a date range")
    public ResponseEntity<ApiResponse<FinanceSummaryResponse>> getSummary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(ApiResponse.ok(financeService.getSummary(from, to)));
    }

    // ── COD collection ────────────────────────────────────────────

    @PostMapping("/finance/orders/{orderId}/cod")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','FINANCE','DISPATCHER')")
    @Operation(summary = "Record COD cash collection for a delivered order")
    public ResponseEntity<ApiResponse<OrderFinancialResponse>> recordCod(
            @PathVariable UUID orderId,
            @Valid @RequestBody CodCollectionRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(financeService.recordCodCollection(orderId, req)));
    }

    // ── Ledger ────────────────────────────────────────────────────

    @GetMapping("/finance/orders/{orderId}/ledger")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','FINANCE')")
    @Operation(summary = "Double-entry ledger entries for an order")
    public ResponseEntity<ApiResponse<List<LedgerEntry>>> getLedger(@PathVariable UUID orderId) {
        return ResponseEntity.ok(ApiResponse.ok(financeService.getLedger(orderId)));
    }

    // ── Driver payouts ────────────────────────────────────────────

    @PostMapping("/finance/payouts/driver")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','FINANCE')")
    @Operation(summary = "Generate a payout batch for a driver")
    public ResponseEntity<ApiResponse<Payout>> generateDriverPayout(
            @Valid @RequestBody GeneratePayoutRequest req
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                financeService.generateDriverPayout(req.getDriverId(), req.getPeriodFrom(), req.getPeriodTo())));
    }

    @GetMapping("/finance/payouts/driver/{driverId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','FINANCE')")
    @Operation(summary = "List payouts for a driver")
    public ResponseEntity<ApiResponse<List<Payout>>> getDriverPayouts(
            @PathVariable UUID driverId,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.paged(
                financeService.getDriverPayouts(driverId, PageRequest.of(page, size))));
    }

    @PostMapping("/finance/payouts/{payoutId}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','FINANCE')")
    @Operation(summary = "Approve a payout — triggers payment step")
    public ResponseEntity<ApiResponse<Payout>> approvePayout(
            @PathVariable UUID payoutId, Authentication auth
    ) {
        UUID approvedBy = UUID.fromString((String) auth.getPrincipal());
        return ResponseEntity.ok(ApiResponse.ok(financeService.approvePayout(payoutId, approvedBy)));
    }

    @PostMapping("/finance/payouts/{payoutId}/paid")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','FINANCE')")
    @Operation(summary = "Mark payout as paid — record bank transfer reference")
    public ResponseEntity<ApiResponse<Payout>> markPayoutPaid(
            @PathVariable UUID payoutId,
            @RequestBody Map<String, String> body
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                financeService.markPayoutPaid(payoutId, body.get("paymentRef"))));
    }

    // ── Store invoices ────────────────────────────────────────────

    @PostMapping("/finance/invoices/store")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','FINANCE')")
    @Operation(summary = "Generate a delivery fee invoice for a store")
    public ResponseEntity<ApiResponse<Invoice>> generateStoreInvoice(
            @RequestParam UUID storeId,
            @RequestParam(required = false) String storeCode,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                financeService.generateStoreInvoice(storeId, storeCode, from, to)));
    }

    @GetMapping("/finance/invoices/store/{storeId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','FINANCE')")
    @Operation(summary = "List invoices for a store")
    public ResponseEntity<ApiResponse<List<Invoice>>> getStoreInvoices(
            @PathVariable UUID storeId,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.paged(
                financeService.getStoreInvoices(storeId, PageRequest.of(page, size))));
    }

    @PostMapping("/finance/invoices/{invoiceId}/paid")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','FINANCE')")
    @Operation(summary = "Mark store invoice as paid")
    public ResponseEntity<ApiResponse<Invoice>> markInvoicePaid(
            @PathVariable UUID invoiceId,
            @RequestBody Map<String, String> body
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                financeService.markInvoicePaid(invoiceId, body.get("paymentRef"))));
    }

    // ── Reconciliation ────────────────────────────────────────────

    @PostMapping("/finance/reconciliation")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','FINANCE')")
    @Operation(summary = "Trigger manual reconciliation run for a date range")
    public ResponseEntity<ApiResponse<ReconciliationBatch>> runReconciliation(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.ok(financeService.runReconciliation(from, to)));
    }
}
