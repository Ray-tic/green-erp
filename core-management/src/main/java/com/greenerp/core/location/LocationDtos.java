package com.greenerp.core.location;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class LocationDtos {

    private LocationDtos() {
    }

    public record Request(
            @NotBlank(message = "Le code est obligatoire")
            @Size(max = 30, message = "Le code ne doit pas dépasser 30 caractères")
            String code,
            @NotBlank(message = "Le nom est obligatoire")
            @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
            String name,
            @Size(max = 255, message = "La description ne doit pas dépasser 255 caractères")
            String description) {
    }

    public record Response(Long id, Long warehouseId, String warehouseCode, String code, String name, String description, boolean active) {

        public static Response from(StorageLocation location) {
            return new Response(
                    location.getId(),
                    location.getWarehouse().getId(),
                    location.getWarehouse().getCode(),
                    location.getCode(),
                    location.getName(),
                    location.getDescription(),
                    location.isActive());
        }
    }

    public record MoveRequest(
            @NotNull(message = "Le produit est obligatoire") Long productId,
            @NotNull(message = "L'entrepôt est obligatoire") Long warehouseId,
            Long fromLocationId,
            Long toLocationId,
            @NotNull(message = "La quantité est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantity,
            @Size(max = 255, message = "Le motif ne doit pas dépasser 255 caractères") String reason) {
    }

    public record LocationQuantity(Long locationId, String locationCode, String locationName, boolean active, BigDecimal quantity) {
    }

    public record PlacementResponse(
            Long productId,
            String productReference,
            String productName,
            String unit,
            Long warehouseId,
            String warehouseCode,
            BigDecimal total,
            BigDecimal unassigned,
            List<LocationQuantity> locations) {
    }

    public record LocationMovementResponse(
            Long id,
            Long productId,
            String productReference,
            Long locationId,
            String locationCode,
            String warehouseCode,
            LocationMovementKind kind,
            BigDecimal quantity,
            BigDecimal balanceAfter,
            Long stockMovementId,
            String reason,
            String performedBy,
            Instant createdAt) {

        public static LocationMovementResponse from(LocationMovement movement) {
            return new LocationMovementResponse(
                    movement.getId(),
                    movement.getProduct().getId(),
                    movement.getProduct().getReference(),
                    movement.getLocation().getId(),
                    movement.getLocation().getCode(),
                    movement.getLocation().getWarehouse().getCode(),
                    movement.getKind(),
                    movement.getQuantity(),
                    movement.getBalanceAfter(),
                    movement.getStockMovementId(),
                    movement.getReason(),
                    movement.getPerformedBy(),
                    movement.getCreatedAt());
        }
    }
}
