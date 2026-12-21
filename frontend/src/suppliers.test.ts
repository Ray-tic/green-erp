import { describe, expect, it } from "vitest";
import { pivotSuppliers } from "./suppliers";
import type { Kpi } from "./types";

const kpi = (metric: string, dimension: string | null, value: number | null): Kpi => ({
  metric,
  dimension,
  value,
  unit: null,
  note: null,
});

describe("pivotSuppliers", () => {
  it("builds one row per supplier and ranks by score with unscored suppliers last", () => {
    const rows = pivotSuppliers([
      kpi("suppliers.evaluation_score", "Bravo", null),
      kpi("suppliers.evaluation_score", "Alpha", 62.5),
      kpi("suppliers.evaluation_score", "Charlie", 90),
      kpi("suppliers.offers_count", "Alpha", 3),
      kpi("suppliers.offers_count", null, 9),
      kpi("stock.active_products", null, 4),
    ]);

    expect(rows.map((row) => row.supplier)).toEqual(["Charlie", "Alpha", "Bravo"]);
    expect(rows[1].values["suppliers.offers_count"]?.value).toBe(3);
  });

  it("keeps a missing value missing instead of turning it into zero", () => {
    const [row] = pivotSuppliers([kpi("suppliers.evaluation_score", "Bravo", null)]);

    expect(row.values["suppliers.evaluation_score"]?.value).toBeNull();
    expect(row.values["suppliers.average_rating"]).toBeUndefined();
  });
});
