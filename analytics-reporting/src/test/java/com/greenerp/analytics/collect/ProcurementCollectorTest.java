package com.greenerp.analytics.collect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.greenerp.analytics.source.SourceClient;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProcurementCollectorTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);

    @Mock
    private SourceClient procurement;

    @Test
    void countsRequestsAndOrdersByStatusAndSumsNonCancelledAmounts() {
        when(procurement.list("/purchase-requests")).thenReturn(List.of(request("ORDERED"), request("CANCELLED")));
        when(procurement.list("/purchase-orders")).thenReturn(List.of(
                order("SENT", "EcoPack", "EUR", 27.3),
                order("RECEIVED", "EcoPack", "EUR", 10.0),
                order("CANCELLED", "AsiaBox", "EUR", 99.0)));

        List<KpiDraft> kpis = new ProcurementCollector(procurement).collect(DAY, DAY);

        assertThat(value(kpis, "procurement.requests_by_status", "ORDERED")).isEqualByComparingTo("1");
        assertThat(value(kpis, "procurement.requests_by_status", "VALIDATED")).isEqualByComparingTo("0");
        assertThat(value(kpis, "procurement.orders_by_status", "CANCELLED")).isEqualByComparingTo("1");
        assertThat(value(kpis, "procurement.open_orders", null)).isEqualByComparingTo("1");
        assertThat(value(kpis, "procurement.ordered_amount", "EcoPack")).isEqualByComparingTo("37.3");
        assertThat(kpis).noneMatch(kpi -> "AsiaBox".equals(kpi.dimension()));
    }

    @Test
    void countsDeliveriesByStatusAndLateOnes() {
        when(procurement.list("/purchase-requests")).thenReturn(List.of());
        when(procurement.list("/purchase-orders")).thenReturn(List.of());
        when(procurement.list("/deliveries")).thenReturn(List.of(
                delivery("IN_TRANSIT", true), delivery("PLANNED", false), delivery("DELIVERED", false)));

        List<KpiDraft> kpis = new ProcurementCollector(procurement).collect(DAY, DAY);

        assertThat(value(kpis, "procurement.deliveries_by_status", "IN_TRANSIT")).isEqualByComparingTo("1");
        assertThat(value(kpis, "procurement.deliveries_by_status", "CANCELLED")).isEqualByComparingTo("0");
        assertThat(value(kpis, "procurement.deliveries_late", null)).isEqualByComparingTo("1");
    }

    private static Map<String, Object> delivery(String status, boolean late) {
        return Map.<String, Object>of("status", status, "late", late);
    }

    private static java.math.BigDecimal value(List<KpiDraft> kpis, String metric, String dimension) {
        return kpis.stream()
                .filter(kpi -> kpi.metric().equals(metric) && java.util.Objects.equals(kpi.dimension(), dimension))
                .findFirst()
                .orElseThrow()
                .value();
    }

    private static Map<String, Object> request(String status) {
        return Map.<String, Object>of("status", status);
    }

    private static Map<String, Object> order(String status, String supplier, String currency, double totalPrice) {
        return Map.<String, Object>of("status", status, "supplierName", supplier, "currency", currency, "totalPrice", totalPrice);
    }
}
