package com.greenerp.procurement.offer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

// Chaque critère est normalisé entre 0 (pire offre) et 1 (meilleure offre). Une donnée environnementale
// absente n'est jamais traitée comme une mesure : le critère est exclu du score de l'offre concernée
// (poids renormalisés) et signalé dans missingCriteria.
@Component
public class OfferComparator {

    public static final String PRICE = "PRICE";
    public static final String LEAD_TIME = "LEAD_TIME";
    public static final String ENVIRONMENT = "ENVIRONMENT";

    public List<OfferDtos.ComparisonEntry> compare(
            List<SupplierOffer> offers, BigDecimal quantity, OfferDtos.Weights weights) {
        if (offers.isEmpty()) {
            return List.of();
        }
        Range priceRange = Range.of(offers.stream().map(offer -> offer.getUnitPrice().doubleValue()).toList());
        Range leadTimeRange = Range.of(offers.stream().map(offer -> offer.getLeadTimeDays().doubleValue()).toList());
        Range environmentRange = Range.of(offers.stream()
                .filter(offer -> offer.getCo2ePerUnitKg() != null)
                .map(offer -> offer.getCo2ePerUnitKg().doubleValue())
                .toList());

        List<Scored> ranked = offers.stream()
                .map(offer -> score(offer, quantity, weights, priceRange, leadTimeRange, environmentRange))
                .sorted(Comparator.<Scored>comparingDouble(Scored::weightedScore).reversed()
                        .thenComparing(scored -> scored.offer().getUnitPrice()))
                .toList();

        List<OfferDtos.ComparisonEntry> entries = new ArrayList<>();
        for (int index = 0; index < ranked.size(); index++) {
            entries.add(ranked.get(index).toEntry(index + 1));
        }
        return entries;
    }

    private Scored score(
            SupplierOffer offer,
            BigDecimal quantity,
            OfferDtos.Weights weights,
            Range priceRange,
            Range leadTimeRange,
            Range environmentRange) {
        double priceScore = priceRange.lowerIsBetter(offer.getUnitPrice().doubleValue());
        double leadTimeScore = leadTimeRange.lowerIsBetter(offer.getLeadTimeDays());
        Double environmentScore = offer.getCo2ePerUnitKg() == null
                ? null
                : environmentRange.lowerIsBetter(offer.getCo2ePerUnitKg().doubleValue());

        double weightedSum = weights.priceWeight() * priceScore + weights.leadTimeWeight() * leadTimeScore;
        double usedWeight = weights.priceWeight() + weights.leadTimeWeight();
        List<String> scoredCriteria = new ArrayList<>();
        List<String> missingCriteria = new ArrayList<>();
        if (weights.priceWeight() > 0) {
            scoredCriteria.add(PRICE);
        }
        if (weights.leadTimeWeight() > 0) {
            scoredCriteria.add(LEAD_TIME);
        }
        if (weights.environmentWeight() > 0) {
            if (environmentScore != null) {
                weightedSum += weights.environmentWeight() * environmentScore;
                usedWeight += weights.environmentWeight();
                scoredCriteria.add(ENVIRONMENT);
            } else {
                missingCriteria.add(ENVIRONMENT);
            }
        }
        double weightedScore = usedWeight == 0 ? 0 : weightedSum / usedWeight;
        BigDecimal totalPrice = offer.getUnitPrice().multiply(quantity);
        return new Scored(offer, totalPrice, priceScore, leadTimeScore, environmentScore, weightedScore,
                scoredCriteria, missingCriteria);
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    private record Range(double min, double max) {

        static Range of(List<Double> values) {
            if (values.isEmpty()) {
                return new Range(0, 0);
            }
            return new Range(
                    values.stream().mapToDouble(Double::doubleValue).min().orElse(0),
                    values.stream().mapToDouble(Double::doubleValue).max().orElse(0));
        }

        double lowerIsBetter(double value) {
            return max == min ? 1.0 : (max - value) / (max - min);
        }
    }

    private record Scored(
            SupplierOffer offer,
            BigDecimal totalPrice,
            double priceScore,
            double leadTimeScore,
            Double environmentScore,
            double weightedScore,
            List<String> scoredCriteria,
            List<String> missingCriteria) {

        OfferDtos.ComparisonEntry toEntry(int rank) {
            return new OfferDtos.ComparisonEntry(
                    OfferDtos.Response.from(offer),
                    totalPrice,
                    round(priceScore),
                    round(leadTimeScore),
                    environmentScore == null ? null : round(environmentScore),
                    round(weightedScore),
                    rank,
                    scoredCriteria,
                    missingCriteria);
        }
    }
}
