package com.greenerp.core.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record LineRequest(
            @NotNull(message = "Le produit est obligatoire") Long productId,
            @NotNull(message = "La quantité est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantity,
            @NotNull(message = "Le prix unitaire est obligatoire")
            @PositiveOrZero(message = "Le prix unitaire ne peut pas être négatif")
            @Digits(integer = 12, fraction = 2, message = "Le prix unitaire accepte 12 chiffres et 2 décimales au maximum")
            BigDecimal unitPrice) {
    }

    public record Request(
            @NotNull(message = "Le client est obligatoire") Long customerId,
            @NotNull(message = "L'entrepôt de livraison est obligatoire") Long warehouseId,
            @Pattern(regexp = "[A-Za-z]{3}", message = "La devise doit comporter 3 lettres (ex. EUR)") String currency,
            @Size(max = 500, message = "Les notes ne doivent pas dépasser 500 caractères") String notes,
            @NotEmpty(message = "La commande doit contenir au moins une ligne")
            @Size(max = 50, message = "Une commande ne peut pas dépasser 50 lignes")
            @Valid
            List<LineRequest> lines) {
    }

    public record LineResponse(
            Long id,
            Long productId,
            String productReference,
            String productName,
            String unit,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal) {

        public static LineResponse from(OrderLine line) {
            return new LineResponse(
                    line.getId(),
                    line.getProduct().getId(),
                    line.getProduct().getReference(),
                    line.getProduct().getName(),
                    line.getProduct().getUnit(),
                    line.getQuantity(),
                    line.getUnitPrice(),
                    line.lineTotal());
        }
    }

    public record Response(
            Long id,
            String number,
            Long customerId,
            String customerName,
            Long warehouseId,
            String warehouseCode,
            OrderStatus status,
            String currency,
            BigDecimal totalAmount,
            String notes,
            String createdBy,
            Instant createdAt,
            Instant confirmedAt,
            Instant deliveredAt,
            Instant cancelledAt,
            List<LineResponse> lines) {

        public static Response from(CustomerOrder order) {
            return new Response(
                    order.getId(),
                    order.getNumber(),
                    order.getCustomer().getId(),
                    order.getCustomer().getName(),
                    order.getWarehouse().getId(),
                    order.getWarehouse().getCode(),
                    order.getStatus(),
                    order.getCurrency(),
                    order.getTotalAmount(),
                    order.getNotes(),
                    order.getCreatedBy(),
                    order.getCreatedAt(),
                    order.getConfirmedAt(),
                    order.getDeliveredAt(),
                    order.getCancelledAt(),
                    order.getLines().stream().map(LineResponse::from).toList());
        }
    }
}
