package com.dms.finance.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data @Builder @JsonInclude(JsonInclude.Include.NON_NULL)
public class FinanceSummaryResponse {
    private LocalDate periodFrom;
    private LocalDate periodTo;
    private Long    orderCount;
    private BigDecimal totalRevenue;        // sum of delivery_fee
    private BigDecimal totalCodExpected;    // sum of cod_amount
    private BigDecimal totalCodCollected;   // sum of cod_collected
    private BigDecimal codVariance;         // collected - expected
    private BigDecimal totalCommissions;    // sum of driver_commission
    private BigDecimal netDmsRevenue;       // totalRevenue - totalCommissions
    private String currency;

    public static FinanceSummaryResponse from(Object[] row, LocalDate from, LocalDate to) {
        if (row == null || row[0] == null) {
            return FinanceSummaryResponse.builder()
                    .periodFrom(from).periodTo(to).orderCount(0L)
                    .totalRevenue(BigDecimal.ZERO).totalCodExpected(BigDecimal.ZERO)
                    .totalCodCollected(BigDecimal.ZERO).codVariance(BigDecimal.ZERO)
                    .totalCommissions(BigDecimal.ZERO).netDmsRevenue(BigDecimal.ZERO)
                    .currency("SAR").build();
        }
        BigDecimal revenue     = toBD(row[0]);
        BigDecimal codExp      = toBD(row[1]);
        BigDecimal codColl     = toBD(row[2]);
        BigDecimal commissions = toBD(row[3]);
        Long count             = row[4] != null ? ((Number) row[4]).longValue() : 0L;
        return FinanceSummaryResponse.builder()
                .periodFrom(from).periodTo(to).orderCount(count)
                .totalRevenue(revenue)
                .totalCodExpected(codExp)
                .totalCodCollected(codColl)
                .codVariance(codColl.subtract(codExp))
                .totalCommissions(commissions)
                .netDmsRevenue(revenue.subtract(commissions))
                .currency("SAR").build();
    }

    private static BigDecimal toBD(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal bd) return bd;
        try { return new BigDecimal(v.toString()); } catch (Exception e) { return BigDecimal.ZERO; }
    }
}
