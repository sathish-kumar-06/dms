package com.dms.finance.service;

import com.dms.finance.dto.request.*;
import com.dms.finance.dto.response.*;
import com.dms.finance.entity.*;
import com.dms.finance.enums.*;
import com.dms.finance.exception.FinanceNotFoundException;
import com.dms.finance.kafka.producer.FinanceEventProducer;
import com.dms.finance.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class FinanceService {

    private final OrderFinancialRepository  financialRepository;
    private final LedgerEntryRepository     ledgerRepository;
    private final PayoutRepository          payoutRepository;
    private final InvoiceRepository         invoiceRepository;
    private final ReconciliationBatchRepository batchRepository;
    private final FeeCalculator             feeCalculator;
    private final FinanceEventProducer      producer;

    // ── Order lifecycle (from dms.order.status.changed) ──────────

    @Transactional
    public void onOrderCreated(Map<String, Object> event) {
        UUID orderId = parseUuid(str(event, "orderId"));
        if (orderId == null || financialRepository.findByOrderId(orderId).isPresent()) return;

        boolean isVendor = "VENDOR_DRIVER".equals(str(event, "driverType"));

        BigDecimal overrideFee = parseBD(event.get("deliveryFee"));
        Double overrideRate    = event.get("commissionRate") != null
                ? Double.parseDouble(event.get("commissionRate").toString()) : null;

        FeeCalculator.FeeBreakdown fees = feeCalculator.calculate(overrideFee, overrideRate, isVendor);

        BigDecimal codAmount = parseBD(event.get("codAmount"));
        if (codAmount == null) codAmount = parseBD(event.get("orderValue"));
        if (codAmount == null) codAmount = BigDecimal.ZERO;

        String paymentMethod = str(event, "paymentMethod");
        if (paymentMethod == null) paymentMethod = "CASH";

        OrderFinancial financial = OrderFinancial.builder()
                .orderId(orderId)
                .trackingCode(str(event, "trackingCode"))
                .storeId(parseUuid(str(event, "storeId")))
                .storeCode(str(event, "storeCode"))
                .driverId(parseUuid(str(event, "driverId")))
                .driverType(str(event, "driverType"))
                .vendorId(parseUuid(str(event, "vendorId")))
                .orderValue(parseBD(event.get("orderValue")) != null ? parseBD(event.get("orderValue")) : BigDecimal.ZERO)
                .deliveryFee(fees.deliveryFee())
                .deliveryFeeVat(fees.deliveryFeeVat())
                .codAmount(codAmount)
                .driverCommission(fees.driverCommission())
                .dmsRevenue(fees.dmsRevenue())
                .paymentMethod(paymentMethod)
                .codStatus("CASH".equals(paymentMethod) ? CodStatus.PENDING : CodStatus.COLLECTED)
                .build();

        financial = financialRepository.save(financial);

        // Ledger: DEBIT Store Receivable + CREDIT DMS Revenue
        postLedger(financial, LedgerEntryType.DELIVERY_REVENUE, "STORE_RECEIVABLE",
                LedgerDirection.DEBIT, fees.deliveryFee(), "STORE", financial.getStoreId(),
                "Delivery fee charged to store " + financial.getStoreCode());
        postLedger(financial, LedgerEntryType.DELIVERY_REVENUE, "DMS_REVENUE",
                LedgerDirection.CREDIT, fees.dmsRevenue(), "DMS", null,
                "DMS revenue on order " + financial.getTrackingCode());
        postLedger(financial, LedgerEntryType.DRIVER_COMMISSION, "DRIVER_PAYABLE",
                LedgerDirection.CREDIT, fees.driverCommission(),
                isVendor ? "VENDOR" : "DRIVER",
                isVendor ? financial.getVendorId() : financial.getDriverId(),
                "Commission owed to driver/vendor");

        if ("CASH".equals(paymentMethod) && codAmount.compareTo(BigDecimal.ZERO) > 0) {
            postLedger(financial, LedgerEntryType.COD_COLLECTED, "COD_RECEIVABLE",
                    LedgerDirection.DEBIT, codAmount, "DRIVER", financial.getDriverId(),
                    "COD receivable — held by driver");
        }

        log.info("OrderFinancial created: {} fee={} cod={}", financial.getTrackingCode(),
                fees.deliveryFee(), codAmount);
    }

    @Transactional
    public void onDriverAssigned(Map<String, Object> event) {
        UUID orderId  = parseUuid(str(event, "orderId"));
        UUID driverId = parseUuid(str(event, "driverId"));
        if (orderId == null) return;

        financialRepository.findByOrderId(orderId).ifPresent(f -> {
            boolean isVendor = "VENDOR_DRIVER".equals(str(event, "driverType"));
            FeeCalculator.FeeBreakdown fees = feeCalculator.calculate(f.getDeliveryFee(), null, isVendor);

            f.setDriverId(driverId);
            f.setDriverType(str(event, "driverType"));
            f.setVendorId(parseUuid(str(event, "vendorId")));
            f.setDriverCommission(fees.driverCommission());
            f.setDmsRevenue(fees.dmsRevenue());
            financialRepository.save(f);
        });
    }

    @Transactional
    public void onCodCollected(UUID orderId, BigDecimal amountCollected, String collectedBy) {
        OrderFinancial f = financialRepository.findByOrderId(orderId)
                .orElseThrow(() -> new FinanceNotFoundException("No financial record for order: " + orderId));

        BigDecimal variance = amountCollected.subtract(f.getCodAmount());
        CodStatus codStatus = variance.compareTo(BigDecimal.ZERO) == 0
                ? CodStatus.COLLECTED
                : (amountCollected.compareTo(BigDecimal.ZERO) > 0 ? CodStatus.PARTIALLY_COLLECTED : CodStatus.FAILED);

        f.setCodCollected(amountCollected);
        f.setCodStatus(codStatus);
        f.setCodCollectedAt(LocalDateTime.now());
        financialRepository.save(f);

        postLedger(f, LedgerEntryType.COD_COLLECTED, "COD_RECEIVABLE",
                LedgerDirection.CREDIT, amountCollected, "DRIVER", f.getDriverId(),
                "COD collected by driver — amount: " + amountCollected);

        producer.publishCodCollected(f);
        log.info("COD collected: {} amount={} status={}", f.getTrackingCode(), amountCollected, codStatus);
    }

    @Transactional
    public void onOrderDelivered(Map<String, Object> event) {
        UUID orderId = parseUuid(str(event, "orderId"));
        if (orderId == null) return;
        financialRepository.findByOrderId(orderId).ifPresent(f -> {
            // Non-cash orders auto-mark COD as COLLECTED
            if (!"CASH".equals(f.getPaymentMethod()) && f.getCodStatus() == CodStatus.PENDING) {
                f.setCodStatus(CodStatus.COLLECTED);
                f.setCodCollected(f.getCodAmount());
                f.setCodCollectedAt(LocalDateTime.now());
                financialRepository.save(f);
            }
        });
    }

    // ── COD (manual confirmation by finance ops) ──────────────────

    @Transactional
    public OrderFinancialResponse recordCodCollection(UUID orderId, CodCollectionRequest req) {
        onCodCollected(orderId, req.getAmountCollected(), req.getCollectedBy());
        return OrderFinancialResponse.from(financialRepository.findByOrderId(orderId).orElseThrow());
    }

    // ── Payout batch ──────────────────────────────────────────────

    @Transactional
    public Payout generateDriverPayout(UUID driverId, LocalDate from, LocalDate to) {
        List<OrderFinancial> unpaid = financialRepository.findUnpaidByDriver(driverId);
        if (unpaid.isEmpty()) throw new IllegalStateException("No unpaid commissions for driver " + driverId);

        BigDecimal gross = unpaid.stream()
                .map(OrderFinancial::getDriverCommission)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String payoutNumber = "PAY-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + "-" + driverId.toString().substring(0, 6).toUpperCase();

        Payout payout = Payout.builder()
                .payoutNumber(payoutNumber)
                .partyType("DRIVER")
                .partyId(driverId)
                .periodFrom(from).periodTo(to)
                .orderCount(unpaid.size())
                .grossAmount(gross).deductions(BigDecimal.ZERO).netAmount(gross)
                .build();

        payout = payoutRepository.save(payout);

        final UUID payoutId = payout.getId();
        for (OrderFinancial f : unpaid) {
            f.setDriverPaidOut(true);
            f.setDriverPayoutId(payoutId);
            financialRepository.save(f);
            postLedger(f, LedgerEntryType.COD_REMITTED, "SETTLEMENT",
                    LedgerDirection.DEBIT, f.getDriverCommission(), "DRIVER", driverId,
                    "Commission payout ref " + payoutNumber);
        }

        producer.publishPayoutGenerated(payout);
        log.info("Driver payout generated: {} orders={} amount={}", payoutNumber, unpaid.size(), gross);
        return payout;
    }

    // ── Invoice ───────────────────────────────────────────────────

    @Transactional
    public Invoice generateStoreInvoice(UUID storeId, String storeCode, LocalDate from, LocalDate to) {
        List<OrderFinancial> uninvoiced = financialRepository.findUninvoicedByStore(storeId);
        if (uninvoiced.isEmpty()) throw new IllegalStateException("No uninvoiced orders for store " + storeId);

        BigDecimal subtotal = uninvoiced.stream()
                .map(OrderFinancial::getDeliveryFee)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal vat      = uninvoiced.stream()
                .map(OrderFinancial::getDeliveryFeeVat)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String invoiceNumber = "INV-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"))
                + "-" + storeId.toString().substring(0, 6).toUpperCase();

        Invoice invoice = Invoice.builder()
                .invoiceNumber(invoiceNumber)
                .storeId(storeId).storeCode(storeCode)
                .periodFrom(from).periodTo(to)
                .orderCount(uninvoiced.size())
                .subtotal(subtotal).vatAmount(vat).totalAmount(subtotal.add(vat))
                .dueDate(to.plusDays(30))
                .status(InvoiceStatus.ISSUED)
                .build();

        invoice = invoiceRepository.save(invoice);
        final UUID invoiceId = invoice.getId();

        for (OrderFinancial f : uninvoiced) {
            f.setStoreInvoiced(true);
            f.setStoreInvoiceId(invoiceId);
            financialRepository.save(f);
            postLedger(f, LedgerEntryType.STORE_INVOICE, "STORE_RECEIVABLE",
                    LedgerDirection.CREDIT, f.getDeliveryFee(), "STORE", storeId,
                    "Store invoice ref " + invoiceNumber);
        }

        log.info("Store invoice generated: {} orders={} total={}", invoiceNumber, uninvoiced.size(), subtotal.add(vat));
        return invoice;
    }

    // ── Reconciliation ────────────────────────────────────────────

    @Transactional
    public ReconciliationBatch runReconciliation(LocalDate from, LocalDate to) {
        String batchNum = "REC-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));

        ReconciliationBatch batch = ReconciliationBatch.builder()
                .batchNumber(batchNum).periodFrom(from).periodTo(to).build();
        batch = batchRepository.save(batch);

        List<OrderFinancial> unreconciled = financialRepository.findUnreconciled();

        BigDecimal codExpected = BigDecimal.ZERO, codCollected = BigDecimal.ZERO,
                   revenue = BigDecimal.ZERO, commissions = BigDecimal.ZERO;

        for (OrderFinancial f : unreconciled) {
            codExpected  = codExpected.add(f.getCodAmount());
            codCollected = codCollected.add(f.getCodCollected());
            revenue      = revenue.add(f.getDmsRevenue());
            commissions  = commissions.add(f.getDriverCommission());

            f.setReconciled(true);
            f.setReconciledAt(LocalDateTime.now());
            f.setReconciliationBatchId(batch.getId());
            financialRepository.save(f);

            postLedger(f, LedgerEntryType.RECONCILIATION, "COD_RECEIVABLE",
                    LedgerDirection.CREDIT, f.getCodCollected(), "DMS", null,
                    "Reconciled in batch " + batchNum);
        }

        BigDecimal variance = codCollected.subtract(codExpected);
        String status = variance.compareTo(BigDecimal.ZERO) == 0
                ? "COMPLETED" : "COMPLETED_WITH_VARIANCE";

        batch.setTotalOrders(unreconciled.size());
        batch.setTotalCodExpected(codExpected);
        batch.setTotalCodCollected(codCollected);
        batch.setTotalCodVariance(variance);
        batch.setTotalDmsRevenue(revenue);
        batch.setTotalDriverPayout(commissions);
        batch.setStatus(status);
        batch.setCompletedAt(LocalDateTime.now());
        batch = batchRepository.save(batch);

        producer.publishReconciliationCompleted(batch);
        log.info("Reconciliation {}: orders={} variance={} status={}", batchNum, unreconciled.size(), variance, status);
        return batch;
    }

    // ── Queries ───────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public OrderFinancialResponse getByOrderId(UUID orderId) {
        return OrderFinancialResponse.from(financialRepository.findByOrderId(orderId)
                .orElseThrow(() -> new FinanceNotFoundException("No financial record: " + orderId)));
    }

    @Transactional(readOnly = true)
    public Page<OrderFinancialResponse> search(UUID storeId, UUID driverId, CodStatus codStatus,
                                                LocalDate from, LocalDate to, Pageable pageable) {
        return financialRepository.search(storeId, driverId, codStatus, from, to, pageable)
                .map(OrderFinancialResponse::from);
    }

    @Transactional(readOnly = true)
    public FinanceSummaryResponse getSummary(LocalDate from, LocalDate to) {
        Object[] row = financialRepository.getSummary(from, to);
        return FinanceSummaryResponse.from(row, from, to);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntry> getLedger(UUID orderId) {
        return ledgerRepository.findByOrderIdOrderByOccurredAtAsc(orderId);
    }

    @Transactional(readOnly = true)
    public Page<Payout> getDriverPayouts(UUID driverId, Pageable pageable) {
        return payoutRepository.findByPartyTypeAndPartyIdOrderByCreatedAtDesc("DRIVER", driverId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<Invoice> getStoreInvoices(UUID storeId, Pageable pageable) {
        return invoiceRepository.findByStoreIdOrderByCreatedAtDesc(storeId, pageable);
    }

    @Transactional
    public Payout approvePayout(UUID payoutId, UUID approvedBy) {
        Payout payout = payoutRepository.findById(payoutId)
                .orElseThrow(() -> new FinanceNotFoundException("Payout not found: " + payoutId));
        payout.setStatus(PayoutStatus.APPROVED);
        payout.setApprovedBy(approvedBy);
        payout.setApprovedAt(LocalDateTime.now());
        return payoutRepository.save(payout);
    }

    @Transactional
    public Payout markPayoutPaid(UUID payoutId, String paymentRef) {
        Payout payout = payoutRepository.findById(payoutId)
                .orElseThrow(() -> new FinanceNotFoundException("Payout not found: " + payoutId));
        payout.setStatus(PayoutStatus.PAID);
        payout.setPaymentRef(paymentRef);
        payout.setPaidAt(LocalDateTime.now());
        return payoutRepository.save(payout);
    }

    @Transactional
    public Invoice markInvoicePaid(UUID invoiceId, String paymentRef) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new FinanceNotFoundException("Invoice not found: " + invoiceId));
        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaymentRef(paymentRef);
        invoice.setPaidAt(LocalDateTime.now());
        return invoiceRepository.save(invoice);
    }

    // ── Helpers ───────────────────────────────────────────────────

    private void postLedger(OrderFinancial f, LedgerEntryType type, String accountType,
                             LedgerDirection direction, BigDecimal amount,
                             String partyType, UUID partyId, String description) {
        ledgerRepository.save(LedgerEntry.builder()
                .orderId(f.getOrderId())
                .trackingCode(f.getTrackingCode())
                .entryType(type)
                .accountType(accountType)
                .direction(direction)
                .amount(amount)
                .partyType(partyType)
                .partyId(partyId)
                .description(description)
                .build());
    }

    private String str(Map<String, Object> m, String k) { Object v = m.get(k); return v != null ? v.toString() : null; }
    private UUID parseUuid(String s) { if (s == null) return null; try { return UUID.fromString(s); } catch (Exception e) { return null; } }
    private BigDecimal parseBD(Object v) { if (v == null) return null; try { return new BigDecimal(v.toString()); } catch (Exception e) { return null; } }
}
