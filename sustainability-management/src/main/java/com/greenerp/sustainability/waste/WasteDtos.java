package com.greenerp.sustainability.waste;

import com.greenerp.sustainability.common.DataQuality;
import com.greenerp.sustainability.emission.CalculationDtos;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class WasteDtos {

    public static final String CALCULATED = "CALCULATED";
    public static final String NOT_CALCULATED = "NOT_CALCULATED";

    private WasteDtos() {
    }

    public record WasteRequest(
            @NotBlank(message = "Le type de déchet est obligatoire")
            @Pattern(regexp = "[A-Za-z0-9_]{2,60}", message = "Le type de déchet doit contenir 2 à 60 lettres, chiffres ou tirets bas")
            String wasteType,
            @NotNull(message = "La quantité est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantityKg,
            @NotNull(message = "La date de début est obligatoire") LocalDate periodStart,
            @NotNull(message = "La date de fin est obligatoire") LocalDate periodEnd,
            @Size(max = 100, message = "Le site ne doit pas dépasser 100 caractères") String site,
            @Size(max = 100, message = "L'activité ne doit pas dépasser 100 caractères") String activity,
            @NotNull(message = "Le niveau de fiabilité est obligatoire") DataQuality dataQuality,
            @Size(max = 255, message = "La source ne doit pas dépasser 255 caractères") String source) {
    }

    public record RecyclingRequest(
            @NotBlank(message = "Le type de déchet est obligatoire")
            @Pattern(regexp = "[A-Za-z0-9_]{2,60}", message = "Le type de déchet doit contenir 2 à 60 lettres, chiffres ou tirets bas")
            String wasteType,
            @NotNull(message = "La quantité est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantityKg,
            @NotNull(message = "Le traitement est obligatoire") Treatment treatment,
            @NotNull(message = "La date de début est obligatoire") LocalDate periodStart,
            @NotNull(message = "La date de fin est obligatoire") LocalDate periodEnd,
            @Size(max = 100, message = "Le site ne doit pas dépasser 100 caractères") String site,
            @Size(max = 100, message = "L'activité ne doit pas dépasser 100 caractères") String activity,
            @NotNull(message = "Le niveau de fiabilité est obligatoire") DataQuality dataQuality,
            @Size(max = 255, message = "La source ne doit pas dépasser 255 caractères") String source) {
    }

    public record WasteResponse(
            Long id,
            String wasteType,
            BigDecimal quantityKg,
            LocalDate periodStart,
            LocalDate periodEnd,
            String site,
            String activity,
            DataQuality dataQuality,
            String source,
            String recordedBy,
            Instant createdAt,
            String emissionStatus,
            CalculationDtos.Response emission) {

        public static WasteResponse from(WasteRecord waste, CalculationDtos.Response emission) {
            return new WasteResponse(
                    waste.getId(),
                    waste.getWasteType(),
                    waste.getQuantityKg(),
                    waste.getPeriodStart(),
                    waste.getPeriodEnd(),
                    waste.getSite(),
                    waste.getActivity(),
                    waste.getDataQuality(),
                    waste.getSource(),
                    waste.getRecordedBy(),
                    waste.getCreatedAt(),
                    emission == null ? NOT_CALCULATED : CALCULATED,
                    emission);
        }
    }

    public record RecyclingResponse(
            Long id,
            String wasteType,
            BigDecimal quantityKg,
            Treatment treatment,
            LocalDate periodStart,
            LocalDate periodEnd,
            String site,
            String activity,
            DataQuality dataQuality,
            String source,
            String recordedBy,
            Instant createdAt) {

        public static RecyclingResponse from(RecyclingRecord record) {
            return new RecyclingResponse(
                    record.getId(),
                    record.getWasteType(),
                    record.getQuantityKg(),
                    record.getTreatment(),
                    record.getPeriodStart(),
                    record.getPeriodEnd(),
                    record.getSite(),
                    record.getActivity(),
                    record.getDataQuality(),
                    record.getSource(),
                    record.getRecordedBy(),
                    record.getCreatedAt());
        }
    }
}
