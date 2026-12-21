package com.greenerp.core.stock;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class StockDtos {

    private StockDtos() {
    }

    public record EntryRequest(
            @NotNull(message = "Le produit est obligatoire") Long productId,
            @NotNull(message = "L'entrepôt est obligatoire") Long warehouseId,
            @NotNull(message = "La quantité est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantity,
            @Size(max = 255, message = "Le motif ne doit pas dépasser 255 caractères") String reason,
            @Size(max = 100, message = "La référence externe ne doit pas dépasser 100 caractères")
            String externalReference,
            Long locationId) {
    }

    public record ExitRequest(
            @NotNull(message = "Le produit est obligatoire") Long productId,
            @NotNull(message = "L'entrepôt est obligatoire") Long warehouseId,
            @NotNull(message = "La quantité est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantity,
            @Size(max = 255, message = "Le motif ne doit pas dépasser 255 caractères") String reason,
            @Size(max = 100, message = "La référence externe ne doit pas dépasser 100 caractères")
            String externalReference,
            Long locationId) {
    }

    public record TransferRequest(
            @NotNull(message = "Le produit est obligatoire") Long productId,
            @NotNull(message = "L'entrepôt source est obligatoire") Long sourceWarehouseId,
            @NotNull(message = "L'entrepôt destination est obligatoire") Long destinationWarehouseId,
            @NotNull(message = "La quantité est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantity,
            @Size(max = 255, message = "Le motif ne doit pas dépasser 255 caractères") String reason) {
    }

    public record StockLevelResponse(
            Long productId,
            String productReference,
            String productName,
            Long warehouseId,
            String warehouseCode,
            String warehouseName,
            BigDecimal quantity,
            String unit) {

        public static StockLevelResponse from(Stock stock) {
            return new StockLevelResponse(
                    stock.getProduct().getId(),
                    stock.getProduct().getReference(),
                    stock.getProduct().getName(),
                    stock.getWarehouse().getId(),
                    stock.getWarehouse().getCode(),
                    stock.getWarehouse().getName(),
                    stock.getQuantity(),
                    stock.getProduct().getUnit());
        }
    }

    public record MovementResponse(
            Long id,
            Long productId,
            String productReference,
            Long warehouseId,
            String warehouseCode,
            MovementType type,
            BigDecimal quantity,
            BigDecimal balanceAfter,
            String reason,
            String externalReference,
            UUID transferId,
            String performedBy,
            Instant createdAt) {

        public static MovementResponse from(StockMovement movement) {
            return new MovementResponse(
                    movement.getId(),
                    movement.getProduct().getId(),
                    movement.getProduct().getReference(),
                    movement.getWarehouse().getId(),
                    movement.getWarehouse().getCode(),
                    movement.getType(),
                    movement.getQuantity(),
                    movement.getBalanceAfter(),
                    movement.getReason(),
                    movement.getExternalReference(),
                    movement.getTransferId(),
                    movement.getPerformedBy(),
                    movement.getCreatedAt());
        }
    }
}
