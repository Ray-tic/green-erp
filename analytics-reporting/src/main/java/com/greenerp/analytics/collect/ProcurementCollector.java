package com.greenerp.analytics.collect;

import com.greenerp.analytics.snapshot.SectionType;
import com.greenerp.analytics.source.Json;
import com.greenerp.analytics.source.SourceClient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component
public class ProcurementCollector implements SectionCollector {

    private static final List<String> REQUEST_STATUSES = List.of("PENDING_VALIDATION", "VALIDATED", "ORDERED", "CANCELLED");
    private static final List<String> ORDER_STATUSES =
            List.of("CREATED", "SENT", "PARTIALLY_RECEIVED", "RECEIVED", "CANCELLED");
    private static final List<String> DELIVERY_STATUSES = List.of("PLANNED", "IN_TRANSIT", "DELIVERED", "CANCELLED");
    private static final Set<String> OPEN_ORDER_STATUSES = Set.of("CREATED", "SENT", "PARTIALLY_RECEIVED");
    private static final String CANCELLED = "CANCELLED";

    private final SourceClient procurement;

    public ProcurementCollector(@Qualifier("procurementClient") SourceClient procurement) {
        this.procurement = procurement;
    }

    @Override
    public SectionType section() {
        return SectionType.PROCUREMENT;
    }

    @Override
    public String source() {
        return "procurement-management";
    }

    @Override
    public List<KpiDraft> collect(LocalDate from, LocalDate to) {
        List<Map<String, Object>> requests = procurement.list("/purchase-requests");
        List<Map<String, Object>> orders = procurement.list("/purchase-orders");
        List<Map<String, Object>> deliveries = procurement.list("/deliveries");

        List<KpiDraft> kpis = new ArrayList<>();
        countByStatus(requests, REQUEST_STATUSES).forEach((status, count) ->
                kpis.add(KpiDraft.count("procurement.requests_by_status", status, count, "demandes")));
        countByStatus(orders, ORDER_STATUSES).forEach((status, count) ->
                kpis.add(KpiDraft.count("procurement.orders_by_status", status, count, "commandes")));
        kpis.add(KpiDraft.count("procurement.open_orders", null,
                orders.stream().filter(order -> OPEN_ORDER_STATUSES.contains(Json.text(order.get("status")))).count(),
                "commandes"));

        countByStatus(deliveries, DELIVERY_STATUSES).forEach((status, count) ->
                kpis.add(KpiDraft.count("procurement.deliveries_by_status", status, count, "livraisons")));
        kpis.add(new KpiDraft("procurement.deliveries_late", null,
                BigDecimal.valueOf(deliveries.stream().filter(delivery -> Json.bool(delivery.get("late"))).count()),
                "livraisons", "Livraisons planifiées ou en transit dont la date prévue est dépassée"));

        Map<AmountKey, BigDecimal> amounts = new LinkedHashMap<>();
        for (Map<String, Object> order : orders) {
            if (CANCELLED.equals(Json.text(order.get("status")))) {
                continue;
            }
            AmountKey key = new AmountKey(Json.text(order.get("supplierName")), Json.text(order.get("currency")));
            amounts.merge(key, Json.decimal(order.get("totalPrice")), BigDecimal::add);
        }
        amounts.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<AmountKey, BigDecimal> entry) -> entry.getKey().supplier()))
                .forEach(entry -> kpis.add(new KpiDraft(
                        "procurement.ordered_amount", entry.getKey().supplier(), entry.getValue(), entry.getKey().currency(),
                        "Commandes non annulées")));
        return kpis;
    }

    private static Map<String, Long> countByStatus(List<Map<String, Object>> items, List<String> knownStatuses) {
        Map<String, Long> counts = new LinkedHashMap<>();
        knownStatuses.forEach(status -> counts.put(status, 0L));
        items.forEach(item -> counts.merge(Json.text(item.get("status")), 1L, Long::sum));
        return counts;
    }

    private record AmountKey(String supplier, String currency) {
    }
}
