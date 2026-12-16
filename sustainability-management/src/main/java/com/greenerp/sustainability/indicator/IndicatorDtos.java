package com.greenerp.sustainability.indicator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class IndicatorDtos {

    private IndicatorDtos() {
    }

    public record Period(
            String period,
            Map<String, BigDecimal> consumptionByResource,
            BigDecimal wasteKg,
            BigDecimal recycledKg,
            BigDecimal recyclingRatePercent,
            BigDecimal emissionsKgCo2e,
            long recordsWithoutEmissionCalculation,
            long recordsNotVerified,
            BigDecimal purchaseEmissionsKgCo2e,
            long purchaseReceptionsWithoutEmissionData) {
    }

    public record Summary(
            LocalDate from,
            LocalDate to,
            String site,
            String activity,
            Map<String, String> consumptionUnits,
            String wasteUnit,
            String emissionsUnit,
            boolean emissionsAreEstimates,
            Set<String> emissionFactorSources,
            Period total,
            List<Period> monthly,
            List<String> warnings) {
    }
}
