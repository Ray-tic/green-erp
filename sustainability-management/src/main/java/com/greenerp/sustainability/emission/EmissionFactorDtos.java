package com.greenerp.sustainability.emission;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class EmissionFactorDtos {

    private EmissionFactorDtos() {
    }

    public record CreateRequest(
            @NotNull(message = "Le type d'activité est obligatoire") ActivityType activityType,
            @NotBlank(message = "Le sujet est obligatoire")
            @Size(max = 60, message = "Le sujet ne doit pas dépasser 60 caractères")
            String subjectCode,
            @NotNull(message = "La valeur du facteur est obligatoire")
            @PositiveOrZero(message = "La valeur du facteur ne peut pas être négative")
            @Digits(integer = 8, fraction = 6, message = "Le facteur accepte 8 chiffres et 6 décimales au maximum")
            BigDecimal valueKgCo2ePerUnit,
            @NotBlank(message = "L'unité est obligatoire")
            @Size(max = 20, message = "L'unité ne doit pas dépasser 20 caractères")
            String unit,
            @NotBlank(message = "La source documentaire est obligatoire")
            @Size(max = 255, message = "La source ne doit pas dépasser 255 caractères")
            String source,
            @NotNull(message = "La date de début de validité est obligatoire") LocalDate validFrom,
            LocalDate validTo,
            @Size(max = 500, message = "Les notes ne doivent pas dépasser 500 caractères") String notes) {
    }

    public record UpdateRequest(
            @NotNull(message = "La valeur du facteur est obligatoire")
            @PositiveOrZero(message = "La valeur du facteur ne peut pas être négative")
            @Digits(integer = 8, fraction = 6, message = "Le facteur accepte 8 chiffres et 6 décimales au maximum")
            BigDecimal valueKgCo2ePerUnit,
            @NotBlank(message = "La source documentaire est obligatoire")
            @Size(max = 255, message = "La source ne doit pas dépasser 255 caractères")
            String source,
            LocalDate validTo,
            @Size(max = 500, message = "Les notes ne doivent pas dépasser 500 caractères") String notes) {
    }

    public record Response(
            Long id,
            ActivityType activityType,
            String subjectCode,
            BigDecimal valueKgCo2ePerUnit,
            String unit,
            String source,
            LocalDate validFrom,
            LocalDate validTo,
            String notes,
            boolean demoData,
            Instant updatedAt) {

        public static Response from(EmissionFactor factor) {
            return new Response(
                    factor.getId(),
                    factor.getActivityType(),
                    factor.getSubjectCode(),
                    factor.getValueKgCo2ePerUnit(),
                    factor.getUnit(),
                    factor.getSource(),
                    factor.getValidFrom(),
                    factor.getValidTo(),
                    factor.getNotes(),
                    factor.isDemoData(),
                    factor.getUpdatedAt());
        }
    }
}
