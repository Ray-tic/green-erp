package com.greenerp.sustainability.purchase;

import com.greenerp.sustainability.common.DataQuality;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class PurchaseEmissionDtos {

    private PurchaseEmissionDtos() {
    }

    public record Response(
            Long id,
            Long receptionId,
            Long purchaseOrderId,
            String productReference,
            String supplierName,
            BigDecimal quantity,
            String unit,
            BigDecimal co2ePerUnitKg,
            DataQuality dataQuality,
            String originCountry,
            String transportMode,
            BigDecimal resultKgCo2e,
            PurchaseEmissionStatus status,
            Boolean estimate,
            String method,
            String source,
            LocalDate receivedOn,
            Instant createdAt) {

        public static Response from(PurchaseEmission emission) {
            return new Response(
                    emission.getId(),
                    emission.getReceptionId(),
                    emission.getPurchaseOrderId(),
                    emission.getProductReference(),
                    emission.getSupplierName(),
                    emission.getQuantity(),
                    emission.getUnit(),
                    emission.getCo2ePerUnitKg(),
                    emission.getDataQuality(),
                    emission.getOriginCountry(),
                    emission.getTransportMode(),
                    emission.getResultKgCo2e(),
                    emission.getStatus(),
                    emission.getEstimate(),
                    emission.getMethod(),
                    emission.getSource(),
                    emission.getReceivedOn(),
                    emission.getCreatedAt());
        }
    }
}
