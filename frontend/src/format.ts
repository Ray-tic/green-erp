const numberFormat = new Intl.NumberFormat("fr-FR", { maximumFractionDigits: 3 });
const dateFormat = new Intl.DateTimeFormat("fr-FR", { dateStyle: "medium" });
const dateTimeFormat = new Intl.DateTimeFormat("fr-FR", { dateStyle: "medium", timeStyle: "short" });

export const MISSING = "Non disponible";

export function formatNumber(value: number | null | undefined): string {
  return value === null || value === undefined ? MISSING : numberFormat.format(value);
}

export function formatQuantity(value: number | null | undefined, unit?: string | null): string {
  const text = formatNumber(value);
  return value === null || value === undefined || !unit ? text : `${text} ${unit}`;
}

export function formatMoney(value: number | null | undefined, currency?: string | null): string {
  if (value === null || value === undefined) {
    return MISSING;
  }
  return currency
    ? new Intl.NumberFormat("fr-FR", { style: "currency", currency }).format(value)
    : numberFormat.format(value);
}

export function formatDate(value: string | null | undefined): string {
  return value ? dateFormat.format(new Date(value)) : "—";
}

export function formatDateTime(value: string | null | undefined): string {
  return value ? dateTimeFormat.format(new Date(value)) : "—";
}

export function todayIso(): string {
  return new Date().toISOString().slice(0, 10);
}

export function monthStartIso(): string {
  const now = new Date();
  return new Date(Date.UTC(now.getFullYear(), now.getMonth(), 1)).toISOString().slice(0, 10);
}

export function toNumber(text: string): number | undefined {
  const normalized = text.trim().replace(",", ".");
  if (normalized === "") {
    return undefined;
  }
  const value = Number(normalized);
  return Number.isFinite(value) ? value : undefined;
}

export function queryString(params: Record<string, string | number | undefined | null>): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== "") {
      search.set(key, String(value));
    }
  }
  const text = search.toString();
  return text ? `?${text}` : "";
}

const metricLabels: Record<string, string> = {
  "stock.active_products": "Produits actifs",
  "stock.products_below_threshold": "Produits sous le seuil minimal",
  "stock.quantity_by_product": "Quantité en stock",
  "procurement.requests_by_status": "Demandes d'achat par statut",
  "procurement.orders_by_status": "Commandes par statut",
  "procurement.open_orders": "Commandes en cours",
  "procurement.ordered_amount": "Montant commandé",
  "suppliers.offers_analyzed": "Offres analysées",
  "suppliers.offers_count": "Offres remises",
  "suppliers.offers_selected": "Offres retenues",
  "suppliers.average_lead_time_days": "Délai moyen proposé",
  "suppliers.offers_with_environmental_data": "Offres avec données CO₂e",
  "suppliers.offers_environmental_verified": "Offres avec CO₂e vérifié",
  "sales.delivered_orders": "Commandes livrées",
  "sales.open_orders": "Commandes en cours",
  "sales.orders_created_by_status": "Commandes créées par statut",
  "sales.revenue": "Chiffre d'affaires",
  "sales.average_order_value": "Panier moyen",
  "sales.top_products_revenue": "Meilleurs produits (chiffre d'affaires)",
  "suppliers.evaluation_score": "Note d'évaluation",
  "suppliers.orders_late": "Commandes en retard",
  "suppliers.average_rating": "Note moyenne des acheteurs",
  "procurement.deliveries_by_status": "Livraisons par statut",
  "procurement.deliveries_late": "Livraisons en retard",
  "sales.invoiced_amount": "Montant facturé",
  "sales.paid_amount": "Montant encaissé",
  "sales.outstanding_amount": "Reste à encaisser",
  "sales.overdue_invoices": "Factures en retard",
  "environment.consumption": "Consommation",
  "environment.waste": "Déchets produits",
  "environment.recycled": "Déchets recyclés ou valorisés",
  "environment.recycling_rate_percent": "Taux de recyclage",
  "environment.emissions_kgco2e": "Émissions (activité)",
  "environment.purchase_emissions_kgco2e": "Émissions des achats",
  "environment.records_without_emission_calculation": "Enregistrements sans calcul d'émissions",
  "environment.purchase_receptions_without_data": "Réceptions sans donnée CO₂e fournisseur",
  "environment.open_alerts": "Alertes ouvertes",
  "environment.warnings": "Avertissements",
};

export function metricLabel(metric: string): string {
  return metricLabels[metric] ?? metric;
}

const statusLabels: Record<string, string> = {
  PENDING_VALIDATION: "À valider",
  VALIDATED: "Validée",
  ORDERED: "Commandée",
  CANCELLED: "Annulée",
  CRITICAL: "Critique",
  WARNING: "Attention",
  LOW_STOCK: "Stock bas",
  LATE_DELIVERY: "Livraison en retard",
  OVERDUE_INVOICE: "Facture échue",
  ENVIRONMENT: "Environnement",
  PLANNED: "Planifiée",
  IN_TRANSIT: "En transit",
  DRAFT: "Brouillon",
  CONFIRMED: "Confirmée",
  DELIVERED: "Livrée",
  ISSUED: "Émise",
  PAID: "Payée",
  CREATED: "Créée",
  SENT: "Envoyée",
  PARTIALLY_RECEIVED: "Partiellement reçue",
  RECEIVED: "Reçue",
  AVAILABLE: "Disponible",
  UNAVAILABLE: "Indisponible",
  NO_DATA: "Aucune donnée",
  OPEN: "Ouverte",
  ACKNOWLEDGED: "Acquittée",
  ENTRY: "Entrée",
  EXIT: "Sortie",
  TRANSFER_IN: "Transfert (entrée)",
  TRANSFER_OUT: "Transfert (sortie)",
  CALCULATED: "Calculé",
  NO_ENVIRONMENTAL_DATA: "Sans donnée fournisseur",
};

export function statusLabel(status: string): string {
  return statusLabels[status] ?? status;
}

const qualityLabels: Record<string, string> = {
  DECLARED: "Déclaré",
  ESTIMATED: "Estimé",
  VERIFIED: "Vérifié",
};

export function qualityLabel(quality: string | null | undefined): string {
  return quality ? qualityLabels[quality] ?? quality : "Aucune donnée";
}
