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
class StockCollectorTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);

    @Mock
    private SourceClient core;

    @Test
    void countsActiveProductsAndThoseBelowTheirThreshold() {
        when(core.list("/products")).thenReturn(List.of(
                product(1, "PAL-001", 10.0, true),
                product(2, "CAR-002", 5.0, true),
                product(3, "OLD-003", 50.0, false)));
        when(core.list("/stock/levels")).thenReturn(List.of(level(1, 4.0), level(1, 3.0), level(2, 20.0)));

        List<KpiDraft> kpis = new StockCollector(core).collect(DAY, DAY);

        assertThat(find(kpis, "stock.active_products", null).value()).isEqualByComparingTo("2");
        assertThat(find(kpis, "stock.products_below_threshold", null).value()).isEqualByComparingTo("1");
        KpiDraft low = find(kpis, "stock.quantity_by_product", "PAL-001");
        assertThat(low.value()).isEqualByComparingTo("7");
        assertThat(low.note()).isEqualTo(StockCollector.BELOW_THRESHOLD_NOTE);
        assertThat(find(kpis, "stock.quantity_by_product", "CAR-002").note()).isNull();
        assertThat(kpis).noneMatch(kpi -> "OLD-003".equals(kpi.dimension()));
    }

    @Test
    void activeProductWithoutStockRowsHasAZeroQuantity() {
        when(core.list("/products")).thenReturn(List.of(product(1, "PAL-001", 10.0, true)));
        when(core.list("/stock/levels")).thenReturn(List.of());

        List<KpiDraft> kpis = new StockCollector(core).collect(DAY, DAY);

        assertThat(find(kpis, "stock.quantity_by_product", "PAL-001").value()).isEqualByComparingTo("0");
        assertThat(find(kpis, "stock.products_below_threshold", null).value()).isEqualByComparingTo("1");
    }

    private static KpiDraft find(List<KpiDraft> kpis, String metric, String dimension) {
        return kpis.stream()
                .filter(kpi -> kpi.metric().equals(metric) && java.util.Objects.equals(kpi.dimension(), dimension))
                .findFirst()
                .orElseThrow();
    }

    private static Map<String, Object> product(int id, String reference, double threshold, boolean active) {
        return Map.<String, Object>of(
                "id", id, "reference", reference, "unit", "pcs", "minimumThreshold", threshold, "active", active);
    }

    private static Map<String, Object> level(int productId, double quantity) {
        return Map.<String, Object>of("productId", productId, "quantity", quantity);
    }
}
