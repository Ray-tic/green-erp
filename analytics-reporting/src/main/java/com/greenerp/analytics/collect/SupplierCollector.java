package com.greenerp.analytics.collect;

import com.greenerp.analytics.snapshot.SectionType;
import com.greenerp.analytics.source.Json;
import com.greenerp.analytics.source.SourceClient;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component
public class SupplierCollector implements SectionCollector {

    private static final int MAX_REQUESTS = 100;
    private static final Set<String> REQUESTS_WITH_OFFERS = Set.of("VALIDATED", "ORDERED");
    private static final String SELECTED = "SELECTED";
    private static final String VERIFIED = "VERIFIED";

    private final SourceClient procurement;

    public SupplierCollector(@Qualifier("procurementClient") SourceClient procurement) {
        this.procurement = procurement;
    }

    @Override
    public SectionType section() {
        return SectionType.SUPPLIERS;
    }

    @Override
    public String source() {
        return "procurement-management";
    }

    @Override
    public List<KpiDraft> collect(LocalDate from, LocalDate to) {
        List<Map<String, Object>> requests = procurement.list("/purchase-requests").stream()
                .filter(request -> REQUESTS_WITH_OFFERS.contains(Json.text(request.get("status"))))
                .limit(MAX_REQUESTS)
                .toList();

        Map<String, Stats> statsBySupplier = new TreeMap<>();
        long analyzedOffers = 0;
        for (Map<String, Object> request : requests) {
            for (Map<String, Object> offer : procurement.list("/purchase-requests/" + request.get("id") + "/offers")) {
                analyzedOffers++;
                statsBySupplier.computeIfAbsent(Json.text(offer.get("supplierName")), name -> new Stats()).add(offer);
            }
        }

        List<KpiDraft> kpis = new ArrayList<>();
        kpis.add(KpiDraft.count("suppliers.offers_analyzed", null, analyzedOffers, "offres"));
        statsBySupplier.forEach((supplier, stats) -> {
            kpis.add(KpiDraft.count("suppliers.offers_count", supplier, stats.offers, "offres"));
            kpis.add(KpiDraft.count("suppliers.offers_selected", supplier, stats.selected, "offres"));
            kpis.add(new KpiDraft("suppliers.average_lead_time_days", supplier, stats.averageLeadTime(), "jours", null));
            kpis.add(KpiDraft.count("suppliers.offers_with_environmental_data", supplier, stats.withEnvironmentalData, "offres"));
            kpis.add(KpiDraft.count("suppliers.offers_environmental_verified", supplier, stats.verified, "offres"));
        });
        addEvaluations(kpis);
        return kpis;
    }

    private void addEvaluations(List<KpiDraft> kpis) {
        for (Map<String, Object> evaluation : procurement.list("/suppliers/evaluations")) {
            String supplier = Json.text(evaluation.get("supplierName"));
            BigDecimal score = Json.decimal(evaluation.get("overallScore"));
            kpis.add(new KpiDraft("suppliers.evaluation_score", supplier, score, "points sur 100",
                    score == null ? "Aucune donnée d'évaluation" : "Critères disponibles uniquement, poids renormalisés"));
            Map<String, Object> counts = Json.map(evaluation.get("counts"));
            kpis.add(KpiDraft.count("suppliers.orders_late", supplier, Json.longValue(counts.get("ordersLate")), "commandes"));
            BigDecimal averageRating = Json.decimal(counts.get("averageRating"));
            kpis.add(new KpiDraft("suppliers.average_rating", supplier, averageRating, "sur 5",
                    averageRating == null ? "Aucune note enregistrée" : null));
        }
    }

    private static final class Stats {

        private long offers;
        private long selected;
        private long withEnvironmentalData;
        private long verified;
        private BigDecimal leadTimeSum = BigDecimal.ZERO;

        void add(Map<String, Object> offer) {
            offers++;
            leadTimeSum = leadTimeSum.add(Json.decimal(offer.get("leadTimeDays")));
            if (SELECTED.equals(Json.text(offer.get("status")))) {
                selected++;
            }
            String quality = Json.text(offer.get("dataQuality"));
            if (quality != null) {
                withEnvironmentalData++;
                if (VERIFIED.equals(quality)) {
                    verified++;
                }
            }
        }

        BigDecimal averageLeadTime() {
            return leadTimeSum.divide(BigDecimal.valueOf(offers), 1, RoundingMode.HALF_UP);
        }
    }
}
