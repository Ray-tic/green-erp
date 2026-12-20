package com.greenerp.analytics.collect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.analytics.source.SourceClient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SupplierCollectorTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);

    @Mock
    private SourceClient procurement;

    @Test
    void aggregatesOffersBySupplierAndIgnoresRequestsWithoutOffers() {
        when(procurement.list("/purchase-requests")).thenReturn(List.of(
                request(1, "VALIDATED"), request(2, "ORDERED"), request(3, "CANCELLED")));
        when(procurement.list("/purchase-requests/1/offers")).thenReturn(List.of(
                offer("Alpha", "SUBMITTED", 7, "VERIFIED"), offer("Bravo", "SUBMITTED", 3, null)));
        when(procurement.list("/purchase-requests/2/offers")).thenReturn(List.of(
                offer("Alpha", "SELECTED", 5, "DECLARED")));

        List<KpiDraft> kpis = new SupplierCollector(procurement).collect(DAY, DAY);

        assertThat(value(kpis, "suppliers.offers_analyzed", null)).isEqualByComparingTo("3");
        assertThat(value(kpis, "suppliers.offers_count", "Alpha")).isEqualByComparingTo("2");
        assertThat(value(kpis, "suppliers.offers_selected", "Alpha")).isEqualByComparingTo("1");
        assertThat(value(kpis, "suppliers.average_lead_time_days", "Alpha")).isEqualByComparingTo("6");
        assertThat(value(kpis, "suppliers.offers_with_environmental_data", "Alpha")).isEqualByComparingTo("2");
        assertThat(value(kpis, "suppliers.offers_environmental_verified", "Alpha")).isEqualByComparingTo("1");
        assertThat(value(kpis, "suppliers.offers_with_environmental_data", "Bravo")).isEqualByComparingTo("0");
        verify(procurement, never()).list("/purchase-requests/3/offers");
    }

    @Test
    void publishesSupplierEvaluationsAndKeepsMissingScoresNull() {
        when(procurement.list("/purchase-requests")).thenReturn(List.of());
        when(procurement.list("/suppliers/evaluations")).thenReturn(List.of(
                evaluation("Alpha", 62.5, 1, 4.0), evaluation("Bravo", null, 0, null)));

        List<KpiDraft> kpis = new SupplierCollector(procurement).collect(DAY, DAY);

        assertThat(value(kpis, "suppliers.evaluation_score", "Alpha")).isEqualByComparingTo("62.5");
        assertThat(value(kpis, "suppliers.orders_late", "Alpha")).isEqualByComparingTo("1");
        assertThat(value(kpis, "suppliers.average_rating", "Alpha")).isEqualByComparingTo("4");
        assertThat(value(kpis, "suppliers.evaluation_score", "Bravo")).isNull();
        assertThat(value(kpis, "suppliers.average_rating", "Bravo")).isNull();
        assertThat(value(kpis, "suppliers.orders_late", "Bravo")).isEqualByComparingTo("0");
    }

    private static Map<String, Object> evaluation(String supplier, Double score, long late, Double averageRating) {
        Map<String, Object> counts = new HashMap<>();
        counts.put("ordersLate", late);
        counts.put("averageRating", averageRating);
        Map<String, Object> evaluation = new HashMap<>();
        evaluation.put("supplierName", supplier);
        evaluation.put("overallScore", score);
        evaluation.put("counts", counts);
        return evaluation;
    }

    private static BigDecimal value(List<KpiDraft> kpis, String metric, String dimension) {
        return kpis.stream()
                .filter(kpi -> kpi.metric().equals(metric) && Objects.equals(kpi.dimension(), dimension))
                .findFirst()
                .orElseThrow()
                .value();
    }

    private static Map<String, Object> request(int id, String status) {
        return Map.<String, Object>of("id", id, "status", status);
    }

    private static Map<String, Object> offer(String supplier, String status, int leadTimeDays, String dataQuality) {
        Map<String, Object> offer = new HashMap<>();
        offer.put("supplierName", supplier);
        offer.put("status", status);
        offer.put("leadTimeDays", leadTimeDays);
        offer.put("dataQuality", dataQuality);
        return offer;
    }
}
