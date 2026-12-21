import type { Kpi } from "./types";

export const SUPPLIER_COLUMNS: { metric: string; label: string }[] = [
  { metric: "suppliers.evaluation_score", label: "Note /100" },
  { metric: "suppliers.orders_late", label: "Commandes en retard" },
  { metric: "suppliers.average_rating", label: "Avis /5" },
  { metric: "suppliers.average_lead_time_days", label: "Délai moyen (j)" },
  { metric: "suppliers.offers_count", label: "Offres" },
  { metric: "suppliers.offers_selected", label: "Retenues" },
  { metric: "suppliers.offers_with_environmental_data", label: "CO₂e renseigné" },
  { metric: "suppliers.offers_environmental_verified", label: "CO₂e vérifié" },
];

export interface SupplierRow {
  supplier: string;
  values: Record<string, Kpi | undefined>;
}

// Une valeur absente reste absente : le tri place les fournisseurs sans note après ceux qui en ont une.
export function pivotSuppliers(kpis: Kpi[]): SupplierRow[] {
  const bySupplier = new Map<string, SupplierRow>();
  for (const kpi of kpis) {
    if (kpi.dimension === null || !SUPPLIER_COLUMNS.some((column) => column.metric === kpi.metric)) {
      continue;
    }
    const row = bySupplier.get(kpi.dimension) ?? { supplier: kpi.dimension, values: {} };
    row.values[kpi.metric] = kpi;
    bySupplier.set(kpi.dimension, row);
  }
  const score = (row: SupplierRow) => row.values["suppliers.evaluation_score"]?.value ?? null;
  return [...bySupplier.values()].sort((left, right) => {
    const leftScore = score(left);
    const rightScore = score(right);
    if (leftScore === null && rightScore === null) {
      return left.supplier.localeCompare(right.supplier, "fr");
    }
    if (leftScore === null) {
      return 1;
    }
    if (rightScore === null) {
      return -1;
    }
    return rightScore - leftScore || left.supplier.localeCompare(right.supplier, "fr");
  });
}
