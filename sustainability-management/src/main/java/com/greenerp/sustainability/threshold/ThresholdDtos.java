package com.greenerp.sustainability.threshold;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class ThresholdDtos {

    private ThresholdDtos() {
    }

    public record Request(
            @NotBlank(message = "Le nom est obligatoire")
            @Size(max = 150, message = "Le nom ne doit pas dépasser 150 caractères")
            String name,
            @NotNull(message = "La mesure surveillée est obligatoire") ThresholdMetric metric,
            @Size(max = 60, message = "Le sujet ne doit pas dépasser 60 caractères") String subjectCode,
            @Size(max = 100, message = "Le site ne doit pas dépasser 100 caractères") String site,
            @NotNull(message = "La limite est obligatoire")
            @Positive(message = "La limite doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La limite accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal limitValue) {
    }

    public record Response(
            Long id,
            String name,
            ThresholdMetric metric,
            String subjectCode,
            String site,
            BigDecimal limitValue,
            String unit,
            boolean active) {

        public static Response from(Threshold threshold) {
            return new Response(
                    threshold.getId(),
                    threshold.getName(),
                    threshold.getMetric(),
                    threshold.getSubjectCode(),
                    threshold.getSite(),
                    threshold.getLimitValue(),
                    threshold.getUnit(),
                    threshold.isActive());
        }
    }

    public record AlertResponse(
            Long id,
            Long thresholdId,
            String thresholdName,
            LocalDate periodMonth,
            BigDecimal observedValue,
            BigDecimal limitValue,
            String unit,
            AlertStatus status,
            String message,
            String acknowledgedBy,
            Instant createdAt,
            Instant updatedAt) {

        public static AlertResponse from(Alert alert) {
            return new AlertResponse(
                    alert.getId(),
                    alert.getThreshold().getId(),
                    alert.getThreshold().getName(),
                    alert.getPeriodMonth(),
                    alert.getObservedValue(),
                    alert.getLimitValue(),
                    alert.getUnit(),
                    alert.getStatus(),
                    alert.getMessage(),
                    alert.getAcknowledgedBy(),
                    alert.getCreatedAt(),
                    alert.getUpdatedAt());
        }
    }
}
