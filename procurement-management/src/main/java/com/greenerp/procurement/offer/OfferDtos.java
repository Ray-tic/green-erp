package com.greenerp.procurement.offer;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class OfferDtos {

    private OfferDtos() {
    }

    public record Request(
            @NotNull(message = "Le fournisseur est obligatoire") Long supplierId,
            @NotNull(message = "Le prix unitaire est obligatoire")
            @Positive(message = "Le prix unitaire doit être strictement positif")
            @Digits(integer = 10, fraction = 4, message = "Le prix accepte 10 chiffres et 4 décimales au maximum")
            BigDecimal unitPrice,
            @NotBlank(message = "La devise est obligatoire")
            @Pattern(regexp = "[A-Z]{3}", message = "La devise doit être un code de 3 lettres majuscules (ex. EUR)")
            String currency,
            @NotNull(message = "Le délai de livraison est obligatoire")
            @PositiveOrZero(message = "Le délai de livraison ne peut pas être négatif")
            Integer leadTimeDays,
            @NotBlank(message = "Le pays d'origine est obligatoire")
            @Size(max = 80, message = "Le pays d'origine ne doit pas dépasser 80 caractères")
            String originCountry,
            @NotNull(message = "Le mode de transport est obligatoire") TransportMode transportMode,
            @PositiveOrZero(message = "Les émissions ne peuvent pas être négatives")
            @Digits(integer = 10, fraction = 4, message = "Les émissions acceptent 10 chiffres et 4 décimales au maximum")
            BigDecimal co2ePerUnitKg,
            DataQuality dataQuality,
            @FutureOrPresent(message = "La date de validité ne peut pas être passée") LocalDate validUntil) {
    }

    public record Response(
            Long id,
            Long purchaseRequestId,
            Long supplierId,
            String supplierName,
            BigDecimal unitPrice,
            String currency,
            Integer leadTimeDays,
            String originCountry,
            TransportMode transportMode,
            BigDecimal co2ePerUnitKg,
            DataQuality dataQuality,
            LocalDate validUntil,
            OfferStatus status,
            Instant createdAt) {

        public static Response from(SupplierOffer offer) {
            return new Response(
                    offer.getId(),
                    offer.getPurchaseRequest().getId(),
                    offer.getSupplier().getId(),
                    offer.getSupplier().getName(),
                    offer.getUnitPrice(),
                    offer.getCurrency(),
                    offer.getLeadTimeDays(),
                    offer.getOriginCountry(),
                    offer.getTransportMode(),
                    offer.getCo2ePerUnitKg(),
                    offer.getDataQuality(),
                    offer.getValidUntil(),
                    offer.getStatus(),
                    offer.getCreatedAt());
        }
    }

    public record Weights(double priceWeight, double leadTimeWeight, double environmentWeight) {
    }

    public record ComparisonEntry(
            Response offer,
            BigDecimal totalPrice,
            double priceScore,
            double leadTimeScore,
            Double environmentScore,
            double weightedScore,
            int rank,
            List<String> scoredCriteria,
            List<String> missingCriteria) {
    }

    public record Comparison(
            Long purchaseRequestId, BigDecimal requestedQuantity, Weights weights, List<ComparisonEntry> entries) {
    }
}
