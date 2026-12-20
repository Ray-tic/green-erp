package com.greenerp.procurement.provenance;

import com.greenerp.procurement.offer.DataQuality;
import com.greenerp.procurement.offer.TransportMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ProvenanceDtos {

    private ProvenanceDtos() {
    }

    public record OriginShare(String originCountry, BigDecimal quantity, BigDecimal sharePercent) {
    }

    public record Line(
            Long purchaseOrderId,
            String supplierName,
            String originCountry,
            TransportMode transportMode,
            BigDecimal co2ePerUnitKg,
            DataQuality dataQuality,
            BigDecimal receivedQuantity,
            String unit,
            Instant lastReceivedAt,
            List<String> lotReferences) {
    }

    public record Provenance(
            Long productId,
            String productReference,
            String unit,
            BigDecimal totalReceived,
            List<OriginShare> byOrigin,
            List<Line> lines) {
    }
}
