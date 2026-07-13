package com.dms.finance.scheduler;

import com.dms.finance.entity.*;
import com.dms.finance.enums.InvoiceStatus;
import com.dms.finance.enums.PayoutStatus;
import com.dms.finance.repository.*;
import com.dms.finance.service.FinanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class FinanceScheduler {

    private final FinanceService financeService;
    private final InvoiceRepository invoiceRepository;
    private final PayoutRepository payoutRepository;

    @Value("${app.finance.reconciliation-window-days:7}")
    private int reconciliationWindowDays;

    /**
     * Daily at 01:00 — reconcile all unreconciled CASH orders.
     * Produces a ReconciliationBatch summary with COD variance report.
     */
    @Scheduled(cron = "${app.finance.reconciliation-cron:0 0 1 * * *}")
    public void dailyReconciliation() {
        LocalDate to   = LocalDate.now().minusDays(1);
        LocalDate from = to.minusDays(reconciliationWindowDays);
        try {
            ReconciliationBatch batch = financeService.runReconciliation(from, to);
            log.info("Scheduled reconciliation complete: batch={} orders={} variance={}",
                    batch.getBatchNumber(), batch.getTotalOrders(), batch.getTotalCodVariance());
        } catch (Exception e) {
            log.error("Scheduled reconciliation failed: {}", e.getMessage(), e);
        }
    }

    /**
     * Every Sunday at 02:00 — flag overdue invoices.
     * Invoices with due_date < today and status = ISSUED → OVERDUE.
     */
    @Scheduled(cron = "0 0 2 * * SUN")
    @Transactional
    public void flagOverdueInvoices() {
        List<Invoice> issued = invoiceRepository.findByStatusOrderByCreatedAtAsc(InvoiceStatus.ISSUED);
        LocalDate today = LocalDate.now();
        int overdue = 0;
        for (Invoice inv : issued) {
            if (inv.getDueDate() != null && inv.getDueDate().isBefore(today)) {
                inv.setStatus(InvoiceStatus.OVERDUE);
                invoiceRepository.save(inv);
                overdue++;
            }
        }
        if (overdue > 0) log.info("Flagged {} invoices as OVERDUE", overdue);
    }

    /**
     * Every Sunday at 03:00 — log pending payouts older than 7 days for ops review.
     * Does NOT auto-approve — finance ops must approve explicitly.
     */
    @Scheduled(cron = "0 0 3 * * SUN")
    public void alertStalePendingPayouts() {
        List<Payout> pending = payoutRepository.findByStatusOrderByCreatedAtAsc(PayoutStatus.PENDING);
        LocalDate threshold = LocalDate.now().minusDays(7);
        long stale = pending.stream()
                .filter(p -> p.getCreatedAt() != null
                        && p.getCreatedAt().toLocalDate().isBefore(threshold))
                .count();
        if (stale > 0) {
            log.warn("FINANCE ALERT: {} pending payout(s) are older than 7 days — review required", stale);
        }
    }
}
