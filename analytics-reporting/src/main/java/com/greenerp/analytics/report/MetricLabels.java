package com.greenerp.analytics.report;

import com.greenerp.analytics.snapshot.SectionStatus;
import com.greenerp.analytics.snapshot.SectionType;
import java.util.Map;

// Libellés français des indicateurs pour le rapport PDF (mêmes textes que l'interface web).
final class MetricLabels {

    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("stock.active_products", "Produits actifs"),
            Map.entry("stock.products_below_threshold", "Produits sous le seuil minimal"),
            Map.entry("stock.quantity_by_product", "Quantité en stock"),
            Map.entry("procurement.requests_by_status", "Demandes d'achat par statut"),
            Map.entry("procurement.orders_by_status", "Commandes par statut"),
            Map.entry("procurement.open_orders", "Commandes en cours"),
            Map.entry("procurement.ordered_amount", "Montant commandé"),
            Map.entry("procurement.deliveries_by_status", "Livraisons par statut"),
            Map.entry("procurement.deliveries_late", "Livraisons en retard"),
            Map.entry("suppliers.offers_analyzed", "Offres analysées"),
            Map.entry("suppliers.offers_count", "Offres remises"),
            Map.entry("suppliers.offers_selected", "Offres retenues"),
            Map.entry("suppliers.average_lead_time_days", "Délai moyen proposé"),
            Map.entry("suppliers.offers_with_environmental_data", "Offres avec données CO2e"),
            Map.entry("suppliers.offers_environmental_verified", "Offres avec CO2e vérifié"),
            Map.entry("suppliers.evaluation_score", "Note d'évaluation"),
            Map.entry("suppliers.orders_late", "Commandes en retard"),
            Map.entry("suppliers.average_rating", "Note moyenne des acheteurs"),
            Map.entry("sales.delivered_orders", "Commandes livrées"),
            Map.entry("sales.open_orders", "Commandes en cours"),
            Map.entry("sales.orders_created_by_status", "Commandes créées par statut"),
            Map.entry("sales.revenue", "Chiffre d'affaires"),
            Map.entry("sales.average_order_value", "Panier moyen"),
            Map.entry("sales.top_products_revenue", "Meilleurs produits (chiffre d'affaires)"),
            Map.entry("sales.invoiced_amount", "Montant facturé"),
            Map.entry("sales.paid_amount", "Montant encaissé"),
            Map.entry("sales.outstanding_amount", "Reste à encaisser"),
            Map.entry("sales.overdue_invoices", "Factures en retard"),
            Map.entry("environment.consumption", "Consommation"),
            Map.entry("environment.waste", "Déchets produits"),
            Map.entry("environment.recycled", "Déchets recyclés ou valorisés"),
            Map.entry("environment.recycling_rate_percent", "Taux de recyclage"),
            Map.entry("environment.emissions_kgco2e", "Émissions (activité)"),
            Map.entry("environment.purchase_emissions_kgco2e", "Émissions des achats"),
            Map.entry("environment.records_without_emission_calculation", "Enregistrements sans calcul d'émissions"),
            Map.entry("environment.purchase_receptions_without_data", "Réceptions sans donnée CO2e fournisseur"),
            Map.entry("environment.open_alerts", "Alertes ouvertes"),
            Map.entry("environment.warnings", "Avertissements"));

    private MetricLabels() {
    }

    static String metric(String metric) {
        return LABELS.getOrDefault(metric, metric);
    }

    static String section(SectionType section) {
        return switch (section) {
            case STOCK -> "Stock";
            case PROCUREMENT -> "Approvisionnement";
            case SUPPLIERS -> "Fournisseurs";
            case ENVIRONMENT -> "Environnement";
            case COMMERCIAL -> "Commercial";
        };
    }

    static String status(SectionStatus status) {
        return switch (status) {
            case AVAILABLE -> "Disponible";
            case UNAVAILABLE -> "Indisponible";
        };
    }
}
