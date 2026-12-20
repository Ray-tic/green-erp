package com.greenerp.procurement.evaluation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class EvaluationDtos {

    private EvaluationDtos() {
    }

    public record RatingRequest(
            Long purchaseOrderId,
            @NotNull(message = "La note est obligatoire")
            @Min(value = 1, message = "La note va de 1 à 5")
            @Max(value = 5, message = "La note va de 1 à 5")
            Integer rating,
            @Size(max = 255, message = "Le commentaire ne doit pas dépasser 255 caractères") String comment) {
    }

    public record RatingResponse(
            Long id, Long supplierId, Long purchaseOrderId, int rating, String comment, String ratedBy, Instant ratedAt) {

        public static RatingResponse from(SupplierRating rating) {
            return new RatingResponse(
                    rating.getId(),
                    rating.getSupplier().getId(),
                    rating.getPurchaseOrder() == null ? null : rating.getPurchaseOrder().getId(),
                    rating.getRating(),
                    rating.getComment(),
                    rating.getRatedBy(),
                    rating.getRatedAt());
        }
    }

    public record Criterion(String code, String label, BigDecimal score, double weight, String basis) {
    }

    public record Counts(
            long ordersEngaged,
            long ordersReceived,
            long ordersCancelled,
            long ordersOnTime,
            long ordersLate,
            BigDecimal averageDelayDays,
            long ratingsCount,
            BigDecimal averageRating,
            long ordersWithEnvironmentalData,
            long ordersWithoutEnvironmentalData) {
    }

    public record Evaluation(
            Long supplierId,
            String supplierName,
            boolean active,
            BigDecimal overallScore,
            List<Criterion> criteria,
            List<String> missingCriteria,
            Counts counts) {
    }
}
