import { describe, expect, it } from "vitest";
import { MISSING, formatMoney, formatNumber, formatQuantity, metricLabel, qualityLabel, queryString, statusLabel, toNumber } from "./format";

describe("format", () => {
  it("shows a missing value explicitly instead of zero", () => {
    expect(formatNumber(null)).toBe(MISSING);
    expect(formatNumber(undefined)).toBe(MISSING);
    expect(formatNumber(0)).toBe("0");
  });

  it("formats numbers in French with at most three decimals", () => {
    expect(formatNumber(1234.5678)).toBe(formatNumber(1234.568));
    expect(formatNumber(0.45)).toContain(",");
  });

  it("appends the unit only when a value exists", () => {
    expect(formatQuantity(7, "pcs")).toContain("pcs");
    expect(formatQuantity(null, "pcs")).toBe(MISSING);
  });

  it("parses decimal input with a comma or a point", () => {
    expect(toNumber("12,5")).toBe(12.5);
    expect(toNumber(" 3.25 ")).toBe(3.25);
    expect(toNumber("")).toBeUndefined();
    expect(toNumber("abc")).toBeUndefined();
  });

  it("builds a query string without empty parameters", () => {
    expect(queryString({ a: 1, b: undefined, c: "", d: "x y" })).toBe("?a=1&d=x+y");
    expect(queryString({})).toBe("");
  });

  it("labels known metrics and keeps unknown ones readable", () => {
    expect(metricLabel("stock.active_products")).toBe("Produits actifs");
    expect(metricLabel("custom.metric")).toBe("custom.metric");
  });

  it("states when no environmental data was provided", () => {
    expect(qualityLabel(null)).toBe("Aucune donnée");
    expect(qualityLabel("VERIFIED")).toBe("Vérifié");
  });

  it("formats money with its currency and never shows a missing amount as zero", () => {
    expect(formatMoney(12.5, "EUR")).toContain("12,50");
    expect(formatMoney(12.5, "EUR")).toContain("€");
    expect(formatMoney(null, "EUR")).toBe(MISSING);
    expect(formatMoney(0, "EUR")).toContain("0,00");
  });

  it("labels the sales metrics and order statuses", () => {
    expect(metricLabel("sales.revenue")).toBe("Chiffre d'affaires");
    expect(statusLabel("DELIVERED")).toBe("Livrée");
    expect(statusLabel("DRAFT")).toBe("Brouillon");
  });

  it("labels the invoice metrics and statuses", () => {
    expect(metricLabel("sales.outstanding_amount")).toBe("Reste à encaisser");
    expect(statusLabel("ISSUED")).toBe("Émise");
    expect(statusLabel("PAID")).toBe("Payée");
  });

  it("labels the delivery and supplier evaluation vocabulary", () => {
    expect(statusLabel("IN_TRANSIT")).toBe("En transit");
    expect(statusLabel("PLANNED")).toBe("Planifiée");
    expect(metricLabel("suppliers.evaluation_score")).toBe("Note d'évaluation");
    expect(metricLabel("procurement.deliveries_late")).toBe("Livraisons en retard");
  });
});
