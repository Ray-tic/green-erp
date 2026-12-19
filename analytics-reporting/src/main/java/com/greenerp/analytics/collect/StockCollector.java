package com.greenerp.analytics.collect;

import com.greenerp.analytics.snapshot.SectionType;
import com.greenerp.analytics.source.Json;
import com.greenerp.analytics.source.SourceClient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component
public class StockCollector implements SectionCollector {

    static final String BELOW_THRESHOLD_NOTE = "Sous le seuil minimal";

    private final SourceClient core;

    public StockCollector(@Qualifier("coreClient") SourceClient core) {
        this.core = core;
    }

    @Override
    public SectionType section() {
        return SectionType.STOCK;
    }

    @Override
    public String source() {
        return "core-management";
    }

    @Override
    public List<KpiDraft> collect(LocalDate from, LocalDate to) {
        List<Map<String, Object>> products = core.list("/products");
        List<Map<String, Object>> levels = core.list("/stock/levels");

        Map<Long, BigDecimal> quantityByProduct = new HashMap<>();
        for (Map<String, Object> level : levels) {
            quantityByProduct.merge(Json.longValue(level.get("productId")), Json.decimal(level.get("quantity")), BigDecimal::add);
        }

        List<KpiDraft> kpis = new ArrayList<>();
        long activeProducts = 0;
        long belowThreshold = 0;
        for (Map<String, Object> product : products) {
            if (!Json.bool(product.get("active"))) {
                continue;
            }
            activeProducts++;
            String reference = Json.text(product.get("reference"));
            String unit = Json.text(product.get("unit"));
            BigDecimal quantity = quantityByProduct.getOrDefault(Json.longValue(product.get("id")), BigDecimal.ZERO);
            BigDecimal threshold = Json.decimal(product.get("minimumThreshold"));
            boolean below = threshold.signum() > 0 && quantity.compareTo(threshold) < 0;
            if (below) {
                belowThreshold++;
            }
            kpis.add(new KpiDraft("stock.quantity_by_product", reference, quantity, unit, below ? BELOW_THRESHOLD_NOTE : null));
            kpis.add(new KpiDraft("stock.threshold_by_product", reference, threshold, unit, null));
        }
        kpis.add(0, KpiDraft.count("stock.active_products", null, activeProducts, "produits"));
        kpis.add(1, KpiDraft.count("stock.products_below_threshold", null, belowThreshold, "produits"));
        return kpis;
    }
}
