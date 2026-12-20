package com.greenerp.procurement.evaluation;

import com.greenerp.procurement.offer.DataQuality;
import com.greenerp.procurement.order.OrderStatus;
import com.greenerp.procurement.order.PurchaseOrder;
import com.greenerp.procurement.supplier.Supplier;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

// Un critère sans donnée n'est jamais noté 0 : il est exclu du score global (poids renormalisés) et listé dans
// missingCriteria. Le critère environnemental mesure la fiabilité des données fournies, pas le niveau d'émissions,
// car comparer des émissions entre produits différents n'aurait aucun sens.
@Component
public class SupplierScorer {

    public static final String PUNCTUALITY = "PUNCTUALITY";
    public static final String QUALITY = "QUALITY";
    public static final String ENVIRONMENTAL_DATA_RELIABILITY = "ENVIRONMENTAL_DATA_RELIABILITY";

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final EvaluationProperties properties;

    public SupplierScorer(EvaluationProperties properties) {
        this.properties = properties;
    }

    public EvaluationDtos.Evaluation score(
            Supplier supplier,
            List<PurchaseOrder> orders,
            Map<Long, Instant> lastReceptionByOrder,
            List<SupplierRating> ratings,
            LocalDate today) {
        List<PurchaseOrder> engaged = orders.stream().filter(SupplierScorer::isEngaged).toList();
        long cancelled = orders.stream().filter(order -> order.getStatus() == OrderStatus.CANCELLED).count();
        long received = engaged.stream().filter(order -> order.getStatus() == OrderStatus.RECEIVED).count();

        Delay delay = delay(engaged, lastReceptionByOrder, today);
        Environment environment = environment(engaged);
        BigDecimal averageRating = ratings.isEmpty()
                ? null
                : BigDecimal.valueOf(ratings.stream().mapToInt(SupplierRating::getRating).average().orElse(0))
                        .setScale(1, RoundingMode.HALF_UP);

        List<EvaluationDtos.Criterion> criteria = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        addCriterion(criteria, missing, PUNCTUALITY, "Ponctualité des livraisons", properties.punctualityWeight(),
                delay.evaluated() == 0 ? null : percent(delay.onTime(), delay.evaluated()),
                delay.evaluated() == 0
                        ? "Aucune commande reçue avec une date prévue"
                        : delay.onTime() + " commande(s) à l'heure sur " + delay.evaluated() + " évaluée(s)");
        addCriterion(criteria, missing, QUALITY, "Qualité (notes des acheteurs)", properties.qualityWeight(),
                averageRating == null ? null : averageRating.subtract(BigDecimal.ONE)
                        .multiply(HUNDRED).divide(BigDecimal.valueOf(4), 1, RoundingMode.HALF_UP),
                averageRating == null ? "Aucune note enregistrée" : "Note moyenne " + averageRating + " / 5 sur " + ratings.size() + " avis");
        addCriterion(criteria, missing, ENVIRONMENTAL_DATA_RELIABILITY, "Fiabilité des données environnementales",
                properties.environmentWeight(), environment.score(),
                environment.withData() == 0
                        ? "Aucune donnée environnementale fournie"
                        : environment.withData() + " commande(s) avec donnée sur " + engaged.size());

        double usedWeight = criteria.stream().filter(c -> c.score() != null).mapToDouble(EvaluationDtos.Criterion::weight).sum();
        BigDecimal overall = usedWeight == 0
                ? null
                : BigDecimal.valueOf(criteria.stream()
                                .filter(c -> c.score() != null)
                                .mapToDouble(c -> c.weight() * c.score().doubleValue())
                                .sum() / usedWeight)
                        .setScale(1, RoundingMode.HALF_UP);

        EvaluationDtos.Counts counts = new EvaluationDtos.Counts(
                engaged.size(), received, cancelled, delay.onTime(), delay.late(), delay.averageDays(),
                ratings.size(), averageRating, environment.withData(), engaged.size() - environment.withData());
        return new EvaluationDtos.Evaluation(
                supplier.getId(), supplier.getName(), supplier.isActive(), overall, criteria, missing, counts);
    }

    private static void addCriterion(
            List<EvaluationDtos.Criterion> criteria, List<String> missing, String code, String label,
            double weight, BigDecimal score, String basis) {
        if (weight <= 0) {
            return;
        }
        criteria.add(new EvaluationDtos.Criterion(code, label, score, weight, basis));
        if (score == null) {
            missing.add(code);
        }
    }

    private static boolean isEngaged(PurchaseOrder order) {
        return order.getStatus() == OrderStatus.SENT
                || order.getStatus() == OrderStatus.PARTIALLY_RECEIVED
                || order.getStatus() == OrderStatus.RECEIVED;
    }

    // Une commande ouverte dont la date prévue est dépassée compte comme en retard : sinon un fournisseur qui ne
    // livre jamais échapperait à l'évaluation.
    private static Delay delay(List<PurchaseOrder> engaged, Map<Long, Instant> lastReceptionByOrder, LocalDate today) {
        long onTime = 0;
        long late = 0;
        long delayDaysTotal = 0;
        for (PurchaseOrder order : engaged) {
            LocalDate expected = order.getExpectedDeliveryOn();
            if (expected == null) {
                continue;
            }
            if (order.getStatus() == OrderStatus.RECEIVED) {
                Instant last = lastReceptionByOrder.get(order.getId());
                if (last == null) {
                    continue;
                }
                LocalDate receivedOn = last.atZone(ZoneOffset.UTC).toLocalDate();
                if (receivedOn.isAfter(expected)) {
                    late++;
                    delayDaysTotal += ChronoUnit.DAYS.between(expected, receivedOn);
                } else {
                    onTime++;
                }
            } else if (expected.isBefore(today)) {
                late++;
                delayDaysTotal += ChronoUnit.DAYS.between(expected, today);
            }
        }
        BigDecimal averageDays = late == 0
                ? null
                : BigDecimal.valueOf(delayDaysTotal).divide(BigDecimal.valueOf(late), 1, RoundingMode.HALF_UP);
        return new Delay(onTime, late, averageDays);
    }

    private Environment environment(List<PurchaseOrder> engaged) {
        double factorSum = 0;
        long withData = 0;
        for (PurchaseOrder order : engaged) {
            DataQuality quality = order.getDataQuality();
            if (quality == null || order.getCo2ePerUnitKg() == null) {
                continue;
            }
            withData++;
            factorSum += switch (quality) {
                case VERIFIED -> properties.verifiedFactor();
                case ESTIMATED -> properties.estimatedFactor();
                case DECLARED -> properties.declaredFactor();
            };
        }
        BigDecimal score = withData == 0
                ? null
                : BigDecimal.valueOf(factorSum / withData * 100).setScale(1, RoundingMode.HALF_UP);
        return new Environment(withData, score);
    }

    private static BigDecimal percent(long part, long total) {
        return BigDecimal.valueOf(part).multiply(HUNDRED).divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    private record Delay(long onTime, long late, BigDecimal averageDays) {

        long evaluated() {
            return onTime + late;
        }
    }

    private record Environment(long withData, BigDecimal score) {
    }
}
