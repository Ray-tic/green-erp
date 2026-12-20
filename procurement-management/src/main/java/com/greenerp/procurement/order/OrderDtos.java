package com.greenerp.procurement.order;

import com.greenerp.procurement.offer.DataQuality;
import com.greenerp.procurement.offer.TransportMode;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record CreateRequest(
            @NotNull(message = "L'offre est obligatoire") Long offerId,
            @NotNull(message = "L'entrepôt de destination est obligatoire") Long destinationWarehouseId) {
    }

    public record ReceptionRequest(
            @NotNull(message = "La quantité est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantity,
            @Size(max = 100, message = "La référence client ne doit pas dépasser 100 caractères")
            String clientReference,
            @Size(max = 255, message = "La note ne doit pas dépasser 255 caractères") String note,
            Long deliveryId,
            @Size(max = 100, message = "Le numéro de lot ne doit pas dépasser 100 caractères") String lotReference) {
    }

    public record Response(
            Long id,
            Long purchaseRequestId,
            Long offerId,
            Long supplierId,
            String supplierName,
            Long productId,
            String productReference,
            String productName,
            String unit,
            BigDecimal quantity,
            BigDecimal receivedQuantity,
            BigDecimal unitPrice,
            String currency,
            BigDecimal co2ePerUnitKg,
            DataQuality dataQuality,
            String originCountry,
            TransportMode transportMode,
            BigDecimal totalPrice,
            Long destinationWarehouseId,
            OrderStatus status,
            String createdBy,
            Instant createdAt,
            Integer leadTimeDays,
            Instant sentAt,
            LocalDate expectedDeliveryOn) {

        public static Response from(PurchaseOrder order) {
            return new Response(
                    order.getId(),
                    order.getPurchaseRequest().getId(),
                    order.getOffer().getId(),
                    order.getSupplier().getId(),
                    order.getSupplier().getName(),
                    order.getProductId(),
                    order.getProductReference(),
                    order.getProductName(),
                    order.getUnit(),
                    order.getQuantity(),
                    order.getReceivedQuantity(),
                    order.getUnitPrice(),
                    order.getCurrency(),
                    order.getCo2ePerUnitKg(),
                    order.getDataQuality(),
                    order.getOriginCountry(),
                    order.getTransportMode(),
                    order.getUnitPrice().multiply(order.getQuantity()),
                    order.getDestinationWarehouseId(),
                    order.getStatus(),
                    order.getCreatedBy(),
                    order.getCreatedAt(),
                    order.getLeadTimeDays(),
                    order.getSentAt(),
                    order.getExpectedDeliveryOn());
        }
    }

    public record ReceptionResponse(
            Long id,
            Long purchaseOrderId,
            BigDecimal quantity,
            String clientReference,
            String note,
            String receivedBy,
            Instant receivedAt,
            Long deliveryId,
            String lotReference) {

        public static ReceptionResponse from(Reception reception) {
            return new ReceptionResponse(
                    reception.getId(),
                    reception.getPurchaseOrder().getId(),
                    reception.getQuantity(),
                    reception.getClientReference(),
                    reception.getNote(),
                    reception.getReceivedBy(),
                    reception.getReceivedAt(),
                    reception.getDelivery() == null ? null : reception.getDelivery().getId(),
                    reception.getLotReference());
        }
    }
}
