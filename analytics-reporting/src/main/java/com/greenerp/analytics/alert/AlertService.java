package com.greenerp.analytics.alert;

import com.greenerp.analytics.source.Json;
import com.greenerp.analytics.source.SourceClient;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

// Les alertes sont lues en direct auprès des services : une source indisponible est signalée sans masquer les autres.
@Service
public class AlertService {

    static final String LOW_STOCK = "LOW_STOCK";
    static final String LATE_DELIVERY = "LATE_DELIVERY";
    static final String OVERDUE_INVOICE = "OVERDUE_INVOICE";
    static final String ENVIRONMENT = "ENVIRONMENT";

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);
    private static final String CORE = "core-management";
    private static final String PROCUREMENT = "procurement-management";
    private static final String SUSTAINABILITY = "sustainability-management";
    private static final long CRITICAL_DELAY_DAYS = 7;
    private static final List<String> SEVERITY_ORDER = List.of(AlertDtos.CRITICAL, AlertDtos.WARNING);

    private final SourceClient core;
    private final SourceClient procurement;
    private final SourceClient sustainability;

    public AlertService(
            @Qualifier("coreClient") SourceClient core,
            @Qualifier("procurementClient") SourceClient procurement,
            @Qualifier("sustainabilityClient") SourceClient sustainability) {
        this.core = core;
        this.procurement = procurement;
        this.sustainability = sustainability;
    }

    public AlertDtos.AlertList current(String type) {
        List<AlertDtos.Alert> alerts = new ArrayList<>();
        Set<String> unavailable = new LinkedHashSet<>();
        collect(CORE, unavailable, alerts, this::lowStock);
        collect(CORE, unavailable, alerts, this::overdueInvoices);
        collect(PROCUREMENT, unavailable, alerts, this::lateDeliveries);
        collect(SUSTAINABILITY, unavailable, alerts, this::environmentAlerts);

        List<AlertDtos.Alert> sorted = alerts.stream()
                .filter(alert -> type == null || type.isBlank() || alert.type().equals(type))
                .sorted(Comparator.comparingInt((AlertDtos.Alert alert) -> SEVERITY_ORDER.indexOf(alert.severity()))
                        .thenComparing(AlertDtos.Alert::type)
                        .thenComparing(AlertDtos.Alert::title))
                .toList();
        return new AlertDtos.AlertList(Instant.now(), sorted, List.copyOf(unavailable));
    }

    private void collect(String source, Set<String> unavailable, List<AlertDtos.Alert> target,
            Supplier<List<AlertDtos.Alert>> reader) {
        try {
            target.addAll(reader.get());
        } catch (RuntimeException exception) {
            log.warn("Alertes indisponibles depuis {} : {}", source, exception.getMessage());
            unavailable.add(source);
        }
    }

    private List<AlertDtos.Alert> lowStock() {
        Map<Long, BigDecimal> quantityByProduct = new HashMap<>();
        for (Map<String, Object> level : core.list("/stock/levels")) {
            quantityByProduct.merge(Json.longValue(level.get("productId")), Json.decimal(level.get("quantity")), BigDecimal::add);
        }
        List<AlertDtos.Alert> alerts = new ArrayList<>();
        for (Map<String, Object> product : core.list("/products")) {
            BigDecimal threshold = Json.decimal(product.get("minimumThreshold"));
            BigDecimal quantity = quantityByProduct.getOrDefault(Json.longValue(product.get("id")), BigDecimal.ZERO);
            if (!Json.bool(product.get("active")) || threshold == null || threshold.signum() <= 0
                    || quantity.compareTo(threshold) >= 0) {
                continue;
            }
            String unit = Json.text(product.get("unit"));
            alerts.add(new AlertDtos.Alert(
                    LOW_STOCK,
                    quantity.signum() <= 0 ? AlertDtos.CRITICAL : AlertDtos.WARNING,
                    "Stock sous le seuil : " + Json.text(product.get("reference")),
                    Json.text(product.get("name")) + " : " + plain(quantity) + " " + unit + " pour un seuil de "
                            + plain(threshold) + " " + unit,
                    CORE));
        }
        return alerts;
    }

    private List<AlertDtos.Alert> overdueInvoices() {
        List<AlertDtos.Alert> alerts = new ArrayList<>();
        for (Map<String, Object> invoice : Json.maps(core.object("/invoices?status=ISSUED&size=100").get("content"))) {
            if (!Json.bool(invoice.get("overdue"))) {
                continue;
            }
            alerts.add(new AlertDtos.Alert(
                    OVERDUE_INVOICE,
                    AlertDtos.WARNING,
                    "Facture échue : " + Json.text(invoice.get("number")),
                    Json.text(invoice.get("customerName")) + " : " + plain(Json.decimal(invoice.get("totalAmount"))) + " "
                            + Json.text(invoice.get("currency")) + ", échue le " + Json.text(invoice.get("dueOn")),
                    CORE));
        }
        return alerts;
    }

    private List<AlertDtos.Alert> lateDeliveries() {
        List<AlertDtos.Alert> alerts = new ArrayList<>();
        for (Map<String, Object> delivery : procurement.list("/deliveries")) {
            if (!Json.bool(delivery.get("late"))) {
                continue;
            }
            long delay = Json.longValue(delivery.get("delayDays"));
            alerts.add(new AlertDtos.Alert(
                    LATE_DELIVERY,
                    delay >= CRITICAL_DELAY_DAYS ? AlertDtos.CRITICAL : AlertDtos.WARNING,
                    "Livraison en retard : commande " + Json.text(delivery.get("purchaseOrderId")),
                    Json.text(delivery.get("supplierName")) + " : " + Json.text(delivery.get("productReference"))
                            + ", prévue le " + Json.text(delivery.get("expectedOn")) + ", " + delay + " jour(s) de retard",
                    PROCUREMENT));
        }
        return alerts;
    }

    private List<AlertDtos.Alert> environmentAlerts() {
        List<AlertDtos.Alert> alerts = new ArrayList<>();
        for (Map<String, Object> alert : sustainability.list("/alerts?status=OPEN")) {
            alerts.add(new AlertDtos.Alert(
                    ENVIRONMENT,
                    AlertDtos.WARNING,
                    Json.text(alert.get("thresholdName")),
                    Json.text(alert.get("message")),
                    SUSTAINABILITY));
        }
        return alerts;
    }

    private static String plain(BigDecimal value) {
        return value == null ? "?" : value.stripTrailingZeros().toPlainString();
    }
}
