package com.greenerp.procurement.delivery;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

public final class DeliveryDtos {

    private DeliveryDtos() {
    }

    public record CreateRequest(
            @NotNull(message = "La quantité annoncée est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantity,
            LocalDate expectedOn,
            @Size(max = 100, message = "Le transporteur ne doit pas dépasser 100 caractères") String carrier,
            @Size(max = 100, message = "Le numéro de suivi ne doit pas dépasser 100 caractères") String trackingReference) {
    }

    public record RescheduleRequest(@NotNull(message = "La nouvelle date prévue est obligatoire") LocalDate expectedOn) {
    }

    public record Response(
            Long id,
            Long purchaseOrderId,
            String supplierName,
            String productReference,
            String unit,
            BigDecimal quantity,
            String carrier,
            String trackingReference,
            DeliveryStatus status,
            LocalDate expectedOn,
            Instant shippedAt,
            Instant deliveredAt,
            boolean late,
            long delayDays,
            String createdBy,
            Instant createdAt) {

        public static Response from(Delivery delivery) {
            LocalDate today = LocalDate.now(ZoneOffset.UTC);
            return new Response(
                    delivery.getId(),
                    delivery.getPurchaseOrder().getId(),
                    delivery.getPurchaseOrder().getSupplier().getName(),
                    delivery.getPurchaseOrder().getProductReference(),
                    delivery.getPurchaseOrder().getUnit(),
                    delivery.getQuantity(),
                    delivery.getCarrier(),
                    delivery.getTrackingReference(),
                    delivery.getStatus(),
                    delivery.getExpectedOn(),
                    delivery.getShippedAt(),
                    delivery.getDeliveredAt(),
                    delivery.isLate(today),
                    delivery.delayDays(today),
                    delivery.getCreatedBy(),
                    delivery.getCreatedAt());
        }
    }
}
