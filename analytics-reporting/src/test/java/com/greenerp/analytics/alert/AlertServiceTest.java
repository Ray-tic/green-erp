package com.greenerp.analytics.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.greenerp.analytics.source.SourceClient;
import com.greenerp.analytics.source.SourceUnavailableException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    @Mock
    private SourceClient core;
    @Mock
    private SourceClient procurement;
    @Mock
    private SourceClient sustainability;

    private AlertService service;

    @BeforeEach
    void setUp() {
        service = new AlertService(core, procurement, sustainability);
    }

    @Test
    void collectsAlertsFromEverySourceAndOrdersCriticalOnesFirst() {
        givenCoreData();
        when(procurement.list("/deliveries")).thenReturn(List.of(
                delivery(true, 9), delivery(true, 2), delivery(false, 0)));
        when(sustainability.list("/alerts?status=OPEN")).thenReturn(List.of(
                Map.<String, Object>of("thresholdName", "Seuil eau", "message", "Consommation d'eau au-dessus du seuil")));

        AlertDtos.AlertList result = service.current(null);

        assertThat(result.unavailableSources()).isEmpty();
        assertThat(result.alerts()).extracting(AlertDtos.Alert::type).containsExactlyInAnyOrder(
                AlertService.LOW_STOCK, AlertService.LOW_STOCK, AlertService.OVERDUE_INVOICE,
                AlertService.LATE_DELIVERY, AlertService.LATE_DELIVERY, AlertService.ENVIRONMENT);
        assertThat(result.alerts().subList(0, 2)).allSatisfy(alert -> assertThat(alert.severity()).isEqualTo(AlertDtos.CRITICAL));
        assertThat(result.alerts().subList(2, 6)).allSatisfy(alert -> assertThat(alert.severity()).isEqualTo(AlertDtos.WARNING));
    }

    @Test
    void stockBelowThresholdIsWarningAndEmptyStockIsCritical() {
        givenCoreData();

        List<AlertDtos.Alert> stock = service.current(AlertService.LOW_STOCK).alerts();

        assertThat(stock).hasSize(2);
        assertThat(stock.get(0).severity()).isEqualTo(AlertDtos.CRITICAL);
        assertThat(stock.get(0).title()).contains("P-EMPTY");
        assertThat(stock.get(1).severity()).isEqualTo(AlertDtos.WARNING);
        assertThat(stock.get(1).detail()).contains("4 pcs pour un seuil de 10 pcs");
    }

    @Test
    void inactiveProductsAndProductsWithoutThresholdNeverRaiseAnAlert() {
        when(core.list("/products")).thenReturn(List.of(
                product(1, "P-OFF", 10, false), product(2, "P-FREE", 0, true)));

        assertThat(service.current(AlertService.LOW_STOCK).alerts()).isEmpty();
    }

    @Test
    void onlyOverdueInvoicesAreReported() {
        givenCoreData();

        List<AlertDtos.Alert> invoices = service.current(AlertService.OVERDUE_INVOICE).alerts();

        assertThat(invoices).hasSize(1);
        assertThat(invoices.get(0).title()).isEqualTo("Facture échue : FAC-000001");
        assertThat(invoices.get(0).detail()).contains("Atelier").contains("150 EUR").contains("2026-12-01");
    }

    @Test
    void unavailableSourceIsReportedWithoutHidingTheOthers() {
        givenCoreData();
        when(procurement.list("/deliveries")).thenThrow(new SourceUnavailableException("procurement-management", new RuntimeException("refused")));

        AlertDtos.AlertList result = service.current(null);

        assertThat(result.unavailableSources()).containsExactly("procurement-management");
        assertThat(result.alerts()).extracting(AlertDtos.Alert::type)
                .contains(AlertService.LOW_STOCK, AlertService.OVERDUE_INVOICE)
                .doesNotContain(AlertService.LATE_DELIVERY);
    }

    private void givenCoreData() {
        when(core.list("/products")).thenReturn(List.of(
                product(1, "P-LOW", 10, true), product(2, "P-EMPTY", 5, true), product(3, "P-OK", 5, true)));
        when(core.list("/stock/levels")).thenReturn(List.of(
                Map.<String, Object>of("productId", 1, "quantity", 4), Map.<String, Object>of("productId", 3, "quantity", 50)));
        when(core.object("/invoices?status=ISSUED&size=100")).thenReturn(Map.<String, Object>of("content", List.of(
                Map.<String, Object>of("number", "FAC-000001", "customerName", "Atelier", "totalAmount", 150.0,
                        "currency", "EUR", "dueOn", "2026-12-01", "overdue", true),
                Map.<String, Object>of("number", "FAC-000002", "customerName", "Autre", "totalAmount", 20.0,
                        "currency", "EUR", "dueOn", "2027-01-30", "overdue", false))));
    }

    private static Map<String, Object> product(long id, String reference, int threshold, boolean active) {
        return Map.<String, Object>of("id", id, "reference", reference, "name", "Produit " + reference, "unit", "pcs",
                "minimumThreshold", threshold, "active", active);
    }

    private static Map<String, Object> delivery(boolean late, int delayDays) {
        return Map.<String, Object>of("purchaseOrderId", 7, "supplierName", "Fournisseur", "productReference", "P-LOW",
                "expectedOn", "2026-12-10", "late", late, "delayDays", delayDays);
    }
}
