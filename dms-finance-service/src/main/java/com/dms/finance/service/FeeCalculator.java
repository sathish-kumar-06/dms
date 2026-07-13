package com.dms.finance.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Calculates all monetary amounts for an order's financial record.
 *
 * In production the delivery_fee and commission_rate would be fetched
 * from a store contract table or the Store Service. For now they come
 * from application.yml defaults, overridable per order via the Kafka event.
 */
@Component
@Slf4j
public class FeeCalculator {

    @Value("${app.finance.vat-rate:0.15}")
    private double vatRate;

    @Value("${app.finance.default-delivery-fee:15.00}")
    private double defaultDeliveryFee;

    @Value("${app.finance.driver-commission-rate:0.70}")
    private double driverCommissionRate;

    public record FeeBreakdown(
            BigDecimal deliveryFee,
            BigDecimal deliveryFeeVat,
            BigDecimal driverCommission,
            BigDecimal dmsRevenue
    ) {}

    /**
     * Compute fee breakdown for an order.
     * @param overrideDeliveryFee nullable — if set, overrides the default
     * @param overrideCommissionRate nullable — if set, overrides the default rate
     * @param isVendorDriver true → commission goes to vendor at full rate
     */
    public FeeBreakdown calculate(BigDecimal overrideDeliveryFee,
                                   Double overrideCommissionRate,
                                   boolean isVendorDriver) {
        BigDecimal fee = overrideDeliveryFee != null
                ? overrideDeliveryFee
                : BigDecimal.valueOf(defaultDeliveryFee);

        double commRate = overrideCommissionRate != null
                ? overrideCommissionRate
                : (isVendorDriver ? 1.0 : driverCommissionRate); // vendors take full fee

        BigDecimal vat        = fee.multiply(BigDecimal.valueOf(vatRate)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal commission  = fee.multiply(BigDecimal.valueOf(commRate)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal revenue     = fee.subtract(commission).setScale(2, RoundingMode.HALF_UP);

        return new FeeBreakdown(fee, vat, commission, revenue);
    }
}
