package com.greenerp.sustainability.consumption;

import com.greenerp.sustainability.common.DataQuality;
import com.greenerp.sustainability.emission.CalculationDtos;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class ConsumptionDtos {

    public static final String CALCULATED = "CALCULATED";
    public static final String NOT_CALCULATED = "NOT_CALCULATED";

    private ConsumptionDtos() {
    }

    public record Request(
            @NotBlank(message = "Le type de ressource est obligatoire")
            @Size(max = 30, message = "Le code ne doit pas dépasser 30 caractères")
            String resourceTypeCode,
            @NotNull(message = "La quantité est obligatoire")
            @Positive(message = "La quantité doit être strictement positive")
            @Digits(integer = 11, fraction = 3, message = "La quantité accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal quantity,
            @NotNull(message = "La date de début est obligatoire") LocalDate periodStart,
            @NotNull(message = "La date de fin est obligatoire") LocalDate periodEnd,
            @Size(max = 100, message = "Le site ne doit pas dépasser 100 caractères") String site,
            @Size(max = 100, message = "L'activité ne doit pas dépasser 100 caractères") String activity,
            @NotNull(message = "Le niveau de fiabilité est obligatoire") DataQuality dataQuality,
            @Size(max = 255, message = "La source ne doit pas dépasser 255 caractères") String source) {
    }

    public record Response(
            Long id,
            String resourceTypeCode,
            BigDecimal quantity,
            String unit,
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

        public static Response from(Consumption consumption, CalculationDtos.Response emission) {
            return new Response(
                    consumption.getId(),
                    consumption.getResourceType().getCode(),
                    consumption.getQuantity(),
                    consumption.getUnit(),
                    consumption.getPeriodStart(),
                    consumption.getPeriodEnd(),
                    consumption.getSite(),
                    consumption.getActivity(),
                    consumption.getDataQuality(),
                    consumption.getSource(),
                    consumption.getRecordedBy(),
                    consumption.getCreatedAt(),
                    emission == null ? NOT_CALCULATED : CALCULATED,
                    emission);
        }
    }
}
