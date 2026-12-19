package com.greenerp.analytics.collect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.greenerp.analytics.source.SourceClient;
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
class EnvironmentCollectorTest {

    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 15);
    private static final String SUMMARY_PATH = "/indicators/summary?from=2026-12-01&to=2026-12-15";

    @Mock
    private SourceClient sustainability;

    @Test
    void missingValuesStayMissingWithAnExplanation() {
        Map<String, Object> total = new HashMap<>();
        total.put("consumptionByResource", Map.of("ELECTRICITY", 1200.0));
        total.put("wasteKg", 0);
        total.put("recycledKg", 0);
        total.put("recyclingRatePercent", null);
        total.put("emissionsKgCo2e", null);
        total.put("purchaseEmissionsKgCo2e", null);
        total.put("recordsWithoutEmissionCalculation", 0);
        total.put("purchaseReceptionsWithoutEmissionData", 0);
        Map<String, Object> summary = new HashMap<>();
        summary.put("total", total);
        summary.put("consumptionUnits", Map.of("ELECTRICITY", "kWh"));
        summary.put("emissionsAreEstimates", false);
        summary.put("warnings", List.of());
        when(sustainability.object(SUMMARY_PATH)).thenReturn(summary);
        when(sustainability.list("/alerts?status=OPEN")).thenReturn(List.of());

        List<KpiDraft> kpis = new EnvironmentCollector(sustainability).collect(FROM, TO);

        KpiDraft emissions = find(kpis, "environment.emissions_kgco2e", null);
        assertThat(emissions.value()).isNull();
        assertThat(emissions.note()).contains("Aucun calcul");
        KpiDraft rate = find(kpis, "environment.recycling_rate_percent", null);
        assertThat(rate.value()).isNull();
        assertThat(rate.note()).contains("non calculable");
        KpiDraft electricity = find(kpis, "environment.consumption", "ELECTRICITY");
        assertThat(electricity.value()).isEqualByComparingTo("1200");
        assertThat(electricity.unit()).isEqualTo("kWh");
    }

    @Test
    void reportsEstimatesAlertsAndWarnings() {
        Map<String, Object> total = new HashMap<>();
        total.put("consumptionByResource", Map.of());
        total.put("wasteKg", 100.0);
        total.put("recycledKg", 50.0);
        total.put("recyclingRatePercent", 50.0);
        total.put("emissionsKgCo2e", 571.5);
        total.put("purchaseEmissionsKgCo2e", 5.2);
        total.put("recordsWithoutEmissionCalculation", 1);
        total.put("purchaseReceptionsWithoutEmissionData", 0);
        Map<String, Object> summary = new HashMap<>();
        summary.put("total", total);
        summary.put("consumptionUnits", Map.of());
        summary.put("emissionsAreEstimates", true);
        summary.put("warnings", List.of("Total partiel"));
        when(sustainability.object(SUMMARY_PATH)).thenReturn(summary);
        when(sustainability.list("/alerts?status=OPEN")).thenReturn(List.of(Map.of("id", 1), Map.of("id", 2)));

        List<KpiDraft> kpis = new EnvironmentCollector(sustainability).collect(FROM, TO);

        KpiDraft emissions = find(kpis, "environment.emissions_kgco2e", null);
        assertThat(emissions.value()).isEqualByComparingTo("571.5");
        assertThat(emissions.note()).contains("Estimation");
        assertThat(find(kpis, "environment.open_alerts", null).value()).isEqualByComparingTo("2");
        assertThat(find(kpis, "environment.warnings", null).note()).isEqualTo("Total partiel");
        assertThat(find(kpis, "environment.purchase_emissions_kgco2e", null).value()).isEqualByComparingTo("5.2");
    }

    private static KpiDraft find(List<KpiDraft> kpis, String metric, String dimension) {
        return kpis.stream()
                .filter(kpi -> kpi.metric().equals(metric) && Objects.equals(kpi.dimension(), dimension))
                .findFirst()
                .orElseThrow();
    }
}
