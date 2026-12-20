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
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

// Une période sans commande livrée produit des indicateurs à valeur nulle avec une note, jamais un zéro inventé.
@Component
public class SalesCollector implements SectionCollector {

    static final String NO_DELIVERY_NOTE = "Aucune commande livrée sur la période";

    private final SourceClient core;

    public SalesCollector(@Qualifier("coreClient") SourceClient core) {
        this.core = core;
    }

    @Override
    public SectionType section() {
        return SectionType.COMMERCIAL;
    }

    @Override
    public String source() {
        return "core-management";
    }

    @Override
    public boolean pointInTime() {
        return false;
    }

    @Override
    public List<KpiDraft> collect(LocalDate from, LocalDate to) {
        Map<String, Object> summary = core.object("/sales/summary?from=" + from + "&to=" + to);

        List<KpiDraft> kpis = new ArrayList<>();
        kpis.add(KpiDraft.count("sales.delivered_orders", null, Json.longValue(summary.get("deliveredOrders")), "commandes"));
        kpis.add(new KpiDraft("sales.open_orders", null, BigDecimal.valueOf(Json.longValue(summary.get("openOrders"))),
                "commandes", "À la date de collecte : brouillons et commandes confirmées"));
        Json.map(summary.get("ordersCreatedByStatus")).forEach((status, count) -> kpis.add(new KpiDraft(
                "sales.orders_created_by_status", status, Json.decimal(count), "commandes", "Commandes créées sur la période")));

        List<Map<String, Object>> revenues = Json.maps(summary.get("revenueByCurrency"));
        if (revenues.isEmpty()) {
            kpis.add(new KpiDraft("sales.revenue", null, null, null, NO_DELIVERY_NOTE));
            kpis.add(new KpiDraft("sales.average_order_value", null, null, null, NO_DELIVERY_NOTE));
        }
        for (Map<String, Object> revenue : revenues) {
            String currency = Json.text(revenue.get("currency"));
            BigDecimal total = Json.decimal(revenue.get("revenue"));
            long orders = Json.longValue(revenue.get("deliveredOrders"));
            kpis.add(new KpiDraft("sales.revenue", currency, total, currency, "Commandes livrées sur la période"));
            kpis.add(new KpiDraft("sales.average_order_value", currency,
                    total.divide(BigDecimal.valueOf(orders), 2, RoundingMode.HALF_UP), currency, "Commandes livrées sur la période"));
        }

        List<Map<String, Object>> topProducts = Json.maps(summary.get("topProducts"));
        if (topProducts.isEmpty()) {
            kpis.add(new KpiDraft("sales.top_products_revenue", null, null, null, NO_DELIVERY_NOTE));
        }
        for (Map<String, Object> product : topProducts) {
            String currency = Json.text(product.get("currency"));
            String quantity = Json.decimal(product.get("quantity")).stripTrailingZeros().toPlainString();
            kpis.add(new KpiDraft(
                    "sales.top_products_revenue",
                    Json.text(product.get("productReference")) + " (" + currency + ")",
                    Json.decimal(product.get("revenue")),
                    currency,
                    Json.text(product.get("productName")) + " — " + quantity + " " + Json.text(product.get("unit")) + " livrés"));
        }

        addAmounts(kpis, "sales.invoiced_amount", summary.get("invoicedByCurrency"),
                "Factures émises sur la période, hors annulées", "Aucune facture émise sur la période");
        addAmounts(kpis, "sales.paid_amount", summary.get("paidByCurrency"),
                "Paiements enregistrés sur la période", "Aucun paiement enregistré sur la période");
        addAmounts(kpis, "sales.outstanding_amount", summary.get("outstandingByCurrency"),
                "À la date de collecte : factures émises non payées", "Aucune facture en attente de paiement");
        BigDecimal overdue = Json.decimal(summary.get("overdueInvoices"));
        kpis.add(new KpiDraft("sales.overdue_invoices", null, overdue, "factures",
                overdue == null ? "Donnée absente de la réponse du Core" : "À la date de collecte : échéance dépassée"));
        return kpis;
    }

    private static void addAmounts(List<KpiDraft> kpis, String metric, Object rows, String note, String noteWhenEmpty) {
        List<Map<String, Object>> amounts = Json.maps(rows);
        if (amounts.isEmpty()) {
            kpis.add(new KpiDraft(metric, null, null, null, noteWhenEmpty));
        }
        for (Map<String, Object> amount : amounts) {
            String currency = Json.text(amount.get("currency"));
            kpis.add(new KpiDraft(metric, currency, Json.decimal(amount.get("amount")), currency, note));
        }
    }
}
