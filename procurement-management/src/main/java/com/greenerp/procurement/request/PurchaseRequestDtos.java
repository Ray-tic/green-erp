package com.greenerp.procurement.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class PurchaseRequestDtos {

    private PurchaseRequestDtos() {
    }

    public record CreateRequest(
            @NotNull(message = "Le produit est obligatoire") Long productId,
            @NotBlank(message = "La référence du produit est obligatoire")
            @Size(max = 50, message = "La référence ne doit pas dépasser 50 caractères")
            String productReference,
            @NotBlank(message = "Le nom du produit est obligatoire")
            @Size(max = 150, message = "Le nom ne doit pas dépasser 150 caractères")
            String productName,
            @NotBlank(message = "L'unité est obligatoire")
            @Size(max = 20, message = "L'unité ne doit pas dépasser 20 caractères")
            String unit,
            @NotNull(message = "La quantité est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantity,
            @Size(max = 255, message = "Le motif ne doit pas dépasser 255 caractères") String reason) {
    }

    public record Response(
            Long id,
            Long productId,
            String productReference,
            String productName,
            String unit,
            BigDecimal requestedQuantity,
            PurchaseRequestStatus status,
            UUID sourceEventId,
            String reason,
            String createdBy,
            Instant createdAt) {

        public static Response from(PurchaseRequest request) {
            return new Response(
                    request.getId(),
                    request.getProductId(),
                    request.getProductReference(),
                    request.getProductName(),
                    request.getUnit(),
                    request.getRequestedQuantity(),
                    request.getStatus(),
                    request.getSourceEventId(),
                    request.getReason(),
                    request.getCreatedBy(),
                    request.getCreatedAt());
        }
    }
}
