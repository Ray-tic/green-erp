package com.greenerp.analytics.collect;

import com.greenerp.analytics.snapshot.SectionType;
import com.greenerp.analytics.source.Json;
import com.greenerp.analytics.source.SourceClient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

// Une valeur absente côté Sustainability reste absente (valeur nulle et note explicative) : elle n'est jamais
// transformée en zéro.
@Component
public class EnvironmentCollector implements SectionCollector {

    private final SourceClient sustainability;

    public EnvironmentCollector(@Qualifier("sustainabilityClient") SourceClient sustainability) {
        this.sustainability = sustainability;
    }

    @Override
    public SectionType section() {
        return SectionType.ENVIRONMENT;
    }

    @Override
    public String source() {
        return "sustainability-management";
    }

    @Override
    public boolean pointInTime() {
        return false;
    }

    @Override
    public List<KpiDraft> collect(LocalDate from, LocalDate to) {
        Map<String, Object> summary = sustainability.object("/indicators/summary?from=" + from + "&to=" + to);
        Map<String, Object> total = Json.map(summary.get("total"));
        Map<String, Object> units = Json.map(summary.get("consumptionUnits"));
        boolean estimates = Json.bool(summary.get("emissionsAreEstimates"));

        List<KpiDraft> kpis = new ArrayList<>();
        Json.map(total.get("consumptionByResource")).forEach((code, quantity) ->
                kpis.add(new KpiDraft("environment.consumption", code, Json.decimal(quantity), Json.text(units.get(code)), null)));
        kpis.add(optional("environment.waste", total.get("wasteKg"), "kg", null, null));
        kpis.add(optional("environment.recycled", total.get("recycledKg"), "kg", null, null));
        kpis.add(optional("environment.recycling_rate_percent", total.get("recyclingRatePercent"), "%",
                "Taux non calculable : aucun déchet sur la période", null));
        kpis.add(optional("environment.emissions_kgco2e", total.get("emissionsKgCo2e"), "kgCO2e",
                "Aucun calcul d'émissions disponible sur la période",
                estimates ? "Estimation : données non vérifiées" : null));
        kpis.add(optional("environment.purchase_emissions_kgco2e", total.get("purchaseEmissionsKgCo2e"), "kgCO2e",
                "Aucune réception d'achat avec donnée CO2e du fournisseur", null));
        kpis.add(KpiDraft.count("environment.records_without_emission_calculation", null,
                Json.longValue(total.get("recordsWithoutEmissionCalculation")), "enregistrements"));
        kpis.add(KpiDraft.count("environment.purchase_receptions_without_data", null,
                Json.longValue(total.get("purchaseReceptionsWithoutEmissionData")), "réceptions"));
        kpis.add(KpiDraft.count("environment.open_alerts", null,
                sustainability.list("/alerts?status=OPEN").size(), "alertes"));

        List<Object> warnings = summary.get("warnings") instanceof List<?> list ? new ArrayList<>(list) : List.of();
        kpis.add(new KpiDraft("environment.warnings", null, BigDecimal.valueOf(warnings.size()), "avertissements",
                warnings.isEmpty() ? null : String.join(" | ", warnings.stream().map(String::valueOf).toList())));
        return kpis;
    }

    private static KpiDraft optional(String metric, Object raw, String unit, String noteWhenMissing, String noteWhenPresent) {
        BigDecimal value = Json.decimal(raw);
        return new KpiDraft(metric, null, value, unit, value == null ? noteWhenMissing : noteWhenPresent);
    }
}
