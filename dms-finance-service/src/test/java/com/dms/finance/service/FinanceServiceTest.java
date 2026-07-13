package com.dms.finance.service;

import com.dms.finance.dto.request.CodCollectionRequest;
import com.dms.finance.entity.*;
import com.dms.finance.enums.*;
import com.dms.finance.exception.FinanceNotFoundException;
import com.dms.finance.kafka.producer.FinanceEventProducer;
import com.dms.finance.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FinanceService Tests")
class FinanceServiceTest {

    @Mock private OrderFinancialRepository  financialRepository;
    @Mock private LedgerEntryRepository     ledgerRepository;
    @Mock private PayoutRepository          payoutRepository;
    @Mock private InvoiceRepository         invoiceRepository;
    @Mock private ReconciliationBatchRepository batchRepository;
    @Mock private FeeCalculator             feeCalculator;
    @Mock private FinanceEventProducer      producer;

    @InjectMocks private FinanceService financeService;

    // ── onOrderCreated ────────────────────────────────────────────

    @Test
    @DisplayName("onOrderCreated — creates financial record and posts ledger entries")
    void onOrderCreated_createsRecord() {
        UUID orderId = UUID.randomUUID();
        Map<String, Object> event = new HashMap<>();
        event.put("orderId",       orderId.toString());
        event.put("trackingCode",  "STR-TEST1234");
        event.put("storeId",       UUID.randomUUID().toString());
        event.put("storeCode",     "STR-001");
        event.put("driverType",    "OWN_DRIVER");
        event.put("codAmount",     "150.00");
        event.put("paymentMethod", "CASH");

        when(financialRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(feeCalculator.calculate(any(), any(), eq(false)))
                .thenReturn(new FeeCalculator.FeeBreakdown(
                        new BigDecimal("15.00"), new BigDecimal("2.25"),
                        new BigDecimal("10.50"), new BigDecimal("4.50")));
        when(financialRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(ledgerRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        financeService.onOrderCreated(event);

        verify(financialRepository).save(argThat(f ->
                f.getTrackingCode().equals("STR-TEST1234") &&
                f.getCodAmount().compareTo(new BigDecimal("150.00")) == 0 &&
                f.getCodStatus() == CodStatus.PENDING));
        // 4 ledger entries: store-debit, dms-credit, commission-credit, cod-debit
        verify(ledgerRepository, times(4)).save(any());
    }

    @Test
    @DisplayName("onOrderCreated — idempotent: skips duplicate orderId")
    void onOrderCreated_idempotent() {
        UUID orderId = UUID.randomUUID();
        when(financialRepository.findByOrderId(orderId))
                .thenReturn(Optional.of(new OrderFinancial()));
        financeService.onOrderCreated(Map.of("orderId", orderId.toString()));
        verify(financialRepository, never()).save(any());
    }

    @Test
    @DisplayName("onOrderCreated — non-CASH order auto-marks COD as COLLECTED")
    void onOrderCreated_nonCash_codCollected() {
        UUID orderId = UUID.randomUUID();
        Map<String, Object> event = new HashMap<>();
        event.put("orderId",       orderId.toString());
        event.put("trackingCode",  "STR-CARD001");
        event.put("storeId",       UUID.randomUUID().toString());
        event.put("driverType",    "OWN_DRIVER");
        event.put("paymentMethod", "CARD");
        event.put("codAmount",     "200.00");

        when(financialRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(feeCalculator.calculate(any(), any(), anyBoolean()))
                .thenReturn(new FeeCalculator.FeeBreakdown(
                        new BigDecimal("15.00"), new BigDecimal("2.25"),
                        new BigDecimal("10.50"), new BigDecimal("4.50")));
        when(financialRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(ledgerRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        financeService.onOrderCreated(event);

        // CARD order should be COLLECTED from the start, no COD_RECEIVABLE ledger entry
        verify(financialRepository).save(argThat(f -> f.getCodStatus() == CodStatus.COLLECTED));
        verify(ledgerRepository, times(3)).save(any()); // no COD_RECEIVABLE entry
    }

    // ── recordCodCollection ───────────────────────────────────────

    @Test
    @DisplayName("recordCodCollection — exact amount → COLLECTED")
    void codCollection_exactAmount_collected() {
        UUID orderId = UUID.randomUUID();
        OrderFinancial existing = OrderFinancial.builder()
                .id(UUID.randomUUID()).orderId(orderId).trackingCode("STR-001")
                .codAmount(new BigDecimal("100.00")).codCollected(BigDecimal.ZERO)
                .codStatus(CodStatus.PENDING).paymentMethod("CASH")
                .build();

        when(financialRepository.findByOrderId(orderId)).thenReturn(Optional.of(existing));
        when(financialRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(ledgerRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        doNothing().when(producer).publishCodCollected(any());

        CodCollectionRequest req = new CodCollectionRequest();
        req.setAmountCollected(new BigDecimal("100.00"));

        financeService.recordCodCollection(orderId, req);

        verify(financialRepository).save(argThat(f ->
                f.getCodStatus() == CodStatus.COLLECTED &&
                f.getCodCollected().compareTo(new BigDecimal("100.00")) == 0));
        verify(producer).publishCodCollected(any());
    }

    @Test
    @DisplayName("recordCodCollection — partial amount → PARTIALLY_COLLECTED")
    void codCollection_partial_partiallyCollected() {
        UUID orderId = UUID.randomUUID();
        OrderFinancial existing = OrderFinancial.builder()
                .id(UUID.randomUUID()).orderId(orderId).trackingCode("STR-002")
                .codAmount(new BigDecimal("100.00")).codCollected(BigDecimal.ZERO)
                .codStatus(CodStatus.PENDING).paymentMethod("CASH")
                .build();

        when(financialRepository.findByOrderId(orderId)).thenReturn(Optional.of(existing));
        when(financialRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(ledgerRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        doNothing().when(producer).publishCodCollected(any());

        CodCollectionRequest req = new CodCollectionRequest();
        req.setAmountCollected(new BigDecimal("75.00"));

        financeService.recordCodCollection(orderId, req);

        verify(financialRepository).save(argThat(f ->
                f.getCodStatus() == CodStatus.PARTIALLY_COLLECTED));
    }

    @Test
    @DisplayName("recordCodCollection — order not found throws FinanceNotFoundException")
    void codCollection_notFound_throws() {
        UUID orderId = UUID.randomUUID();
        when(financialRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        CodCollectionRequest req = new CodCollectionRequest();
        req.setAmountCollected(new BigDecimal("50.00"));
        assertThatThrownBy(() -> financeService.recordCodCollection(orderId, req))
                .isInstanceOf(FinanceNotFoundException.class);
    }

    // ── generateDriverPayout ──────────────────────────────────────

    @Test
    @DisplayName("generateDriverPayout — batches all unpaid commissions")
    void generatePayout_batchesUnpaid() {
        UUID driverId = UUID.randomUUID();
        List<OrderFinancial> unpaid = List.of(
                OrderFinancial.builder().id(UUID.randomUUID()).orderId(UUID.randomUUID())
                        .trackingCode("A").driverId(driverId)
                        .driverCommission(new BigDecimal("10.50")).build(),
                OrderFinancial.builder().id(UUID.randomUUID()).orderId(UUID.randomUUID())
                        .trackingCode("B").driverId(driverId)
                        .driverCommission(new BigDecimal("10.50")).build()
        );

        when(financialRepository.findUnpaidByDriver(driverId)).thenReturn(unpaid);
        when(payoutRepository.save(any())).thenAnswer(i -> {
            Payout p = i.getArgument(0);
            ReflectionTestUtils.setField(p, "id", UUID.randomUUID());
            return p;
        });
        when(financialRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(ledgerRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        doNothing().when(producer).publishPayoutGenerated(any());

        Payout payout = financeService.generateDriverPayout(
                driverId, java.time.LocalDate.now().minusDays(7), java.time.LocalDate.now());

        assertThat(payout.getOrderCount()).isEqualTo(2);
        assertThat(payout.getNetAmount()).isEqualByComparingTo(new BigDecimal("21.00"));
        verify(producer).publishPayoutGenerated(any());
    }

    @Test
    @DisplayName("generateDriverPayout — no unpaid commissions throws IllegalStateException")
    void generatePayout_empty_throws() {
        UUID driverId = UUID.randomUUID();
        when(financialRepository.findUnpaidByDriver(driverId)).thenReturn(List.of());
        assertThatThrownBy(() -> financeService.generateDriverPayout(
                driverId, java.time.LocalDate.now().minusDays(7), java.time.LocalDate.now()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No unpaid commissions");
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@ExtendWith(MockitoExtension.class)
@DisplayName("FeeCalculator Tests")
class FeeCalculatorTest {

    private final FeeCalculator calc = new FeeCalculator();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(calc, "vatRate",              0.15);
        ReflectionTestUtils.setField(calc, "defaultDeliveryFee",   15.00);
        ReflectionTestUtils.setField(calc, "driverCommissionRate", 0.70);
    }

    @Test
    @DisplayName("Own driver: 70% commission, 30% DMS revenue, 15% VAT on fee")
    void ownDriver_defaultRates() {
        var b = calc.calculate(null, null, false);
        assertThat(b.deliveryFee()).isEqualByComparingTo("15.00");
        assertThat(b.deliveryFeeVat()).isEqualByComparingTo("2.25");
        assertThat(b.driverCommission()).isEqualByComparingTo("10.50");
        assertThat(b.dmsRevenue()).isEqualByComparingTo("4.50");
    }

    @Test
    @DisplayName("Vendor driver: 100% of fee goes to vendor, 0% DMS revenue")
    void vendorDriver_fullCommission() {
        var b = calc.calculate(null, null, true);
        assertThat(b.driverCommission()).isEqualByComparingTo("15.00");
        assertThat(b.dmsRevenue()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Override delivery fee is respected")
    void overrideFee() {
        var b = calc.calculate(new BigDecimal("25.00"), null, false);
        assertThat(b.deliveryFee()).isEqualByComparingTo("25.00");
        assertThat(b.deliveryFeeVat()).isEqualByComparingTo("3.75");
    }

    @Test
    @DisplayName("Override commission rate is respected")
    void overrideRate() {
        var b = calc.calculate(null, 0.80, false);
        assertThat(b.driverCommission()).isEqualByComparingTo("12.00");
        assertThat(b.dmsRevenue()).isEqualByComparingTo("3.00");
    }

    @Test
    @DisplayName("Zero delivery fee produces zero amounts")
    void zeroFee() {
        var b = calc.calculate(BigDecimal.ZERO, null, false);
        assertThat(b.deliveryFee()).isEqualByComparingTo("0.00");
        assertThat(b.driverCommission()).isEqualByComparingTo("0.00");
        assertThat(b.dmsRevenue()).isEqualByComparingTo("0.00");
    }
}
