package com.greenerp.analytics.collect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.greenerp.analytics.source.SourceClient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SalesCollectorTest {

    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 19);
    private static final String SUMMARY_PATH = "/sales/summary?from=2026-12-01&to=2026-12-19";

    @Mock
    private SourceClient core;

    @Test
    void mapsRevenueOrdersAndTopProductsFromTheCoreSummary() {
        Map<String, Object> statuses = new LinkedHashMap<>();
        statuses.put("DRAFT", 1);
        statuses.put("DELIVERED", 3);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("deliveredOrders", 3);
        summary.put("openOrders", 2);
        summary.put("ordersCreatedByStatus", statuses);
        summary.put("revenueByCurrency", List.of(Map.of("currency", "EUR", "revenue", 100.0, "deliveredOrders", 3)));
        summary.put("topProducts", List.of(Map.of(
                "currency", "EUR", "productReference", "P-001", "productName", "Palette",
                "unit", "pcs", "quantity", 12.5, "revenue", 80.0)));
        summary.put("invoicedByCurrency", List.of(Map.of("currency", "EUR", "amount", 90.0, "invoices", 2)));
        summary.put("paidByCurrency", List.of(Map.of("currency", "EUR", "amount", 40.0, "invoices", 1)));
        summary.put("outstandingByCurrency", List.of(Map.of("currency", "EUR", "amount", 50.0, "invoices", 1)));
        summary.put("overdueInvoices", 1);
        when(core.object(SUMMARY_PATH)).thenReturn(summary);

        List<KpiDraft> kpis = new SalesCollector(core).collect(FROM, TO);

        assertThat(value(kpis, "sales.delivered_orders", null)).isEqualByComparingTo("3");
        assertThat(value(kpis, "sales.open_orders", null)).isEqualByComparingTo("2");
        assertThat(value(kpis, "sales.orders_created_by_status", "DELIVERED")).isEqualByComparingTo("3");
        assertThat(value(kpis, "sales.revenue", "EUR")).isEqualByComparingTo("100");
        assertThat(value(kpis, "sales.average_order_value", "EUR")).isEqualByComparingTo("33.33");
        KpiDraft top = kpi(kpis, "sales.top_products_revenue", "P-001 (EUR)");
        assertThat(top.value()).isEqualByComparingTo("80");
        assertThat(top.unit()).isEqualTo("EUR");
        assertThat(top.note()).contains("Palette").contains("12.5 pcs");
        assertThat(value(kpis, "sales.invoiced_amount", "EUR")).isEqualByComparingTo("90");
        assertThat(value(kpis, "sales.paid_amount", "EUR")).isEqualByComparingTo("40");
        assertThat(value(kpis, "sales.outstanding_amount", "EUR")).isEqualByComparingTo("50");
        assertThat(value(kpis, "sales.overdue_invoices", null)).isEqualByComparingTo("1");
    }

    @Test
    void periodWithoutDeliveryKeepsMissingValuesNullWithAnExplanation() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("deliveredOrders", 0);
        summary.put("openOrders", 0);
        summary.put("ordersCreatedByStatus", Map.of());
        summary.put("revenueByCurrency", List.of());
        summary.put("topProducts", List.of());
        summary.put("invoicedByCurrency", List.of());
        summary.put("paidByCurrency", List.of());
        summary.put("outstandingByCurrency", List.of());
        summary.put("overdueInvoices", 0);
        when(core.object(SUMMARY_PATH)).thenReturn(summary);

        List<KpiDraft> kpis = new SalesCollector(core).collect(FROM, TO);

        KpiDraft revenue = kpi(kpis, "sales.revenue", null);
        assertThat(revenue.value()).isNull();
        assertThat(revenue.note()).isEqualTo(SalesCollector.NO_DELIVERY_NOTE);
        assertThat(kpi(kpis, "sales.average_order_value", null).value()).isNull();
        assertThat(kpi(kpis, "sales.top_products_revenue", null).value()).isNull();
        assertThat(value(kpis, "sales.delivered_orders", null)).isEqualByComparingTo("0");
        assertThat(kpi(kpis, "sales.invoiced_amount", null).value()).isNull();
        assertThat(kpi(kpis, "sales.paid_amount", null).note()).isEqualTo("Aucun paiement enregistré sur la période");
        assertThat(kpi(kpis, "sales.outstanding_amount", null).value()).isNull();
        assertThat(value(kpis, "sales.overdue_invoices", null)).isEqualByComparingTo("0");
    }

    private static BigDecimal value(List<KpiDraft> kpis, String metric, String dimension) {
        return kpi(kpis, metric, dimension).value();
    }

    private static KpiDraft kpi(List<KpiDraft> kpis, String metric, String dimension) {
        return kpis.stream()
                .filter(kpi -> kpi.metric().equals(metric) && Objects.equals(kpi.dimension(), dimension))
                .findFirst()
                .orElseThrow();
    }
}
