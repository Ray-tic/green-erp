package com.greenerp.sustainability.emission;

import com.greenerp.sustainability.common.DataQuality;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class CalculationDtos {

    private CalculationDtos() {
    }

    public record Response(
            Long id,
            EmissionSourceType sourceType,
            Long sourceId,
            BigDecimal inputQuantity,
            String inputUnit,
            DataQuality inputDataQuality,
            Long factorId,
            BigDecimal factorValueKgCo2ePerUnit,
            String factorUnit,
            String factorSource,
            LocalDate factorValidFrom,
            BigDecimal resultKgCo2e,
            boolean estimate,
            String method,
            Instant calculatedAt,
            Instant supersededAt) {

        public static Response from(EmissionCalculation calculation) {
            return new Response(
                    calculation.getId(),
                    calculation.getSourceType(),
                    calculation.getSourceId(),
                    calculation.getInputQuantity(),
                    calculation.getInputUnit(),
                    calculation.getInputDataQuality(),
                    calculation.getFactor().getId(),
                    calculation.getFactorValue(),
                    calculation.getFactorUnit(),
                    calculation.getFactorSource(),
                    calculation.getFactorValidFrom(),
                    calculation.getResultKgCo2e(),
                    calculation.isEstimate(),
                    calculation.getMethod(),
                    calculation.getCalculatedAt(),
                    calculation.getSupersededAt());
        }
    }

    public record RecalculationResult(int calculated, int stillWithoutFactor) {
    }
}
