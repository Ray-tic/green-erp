import { describe, expect, it } from "vitest";
import { MISSING, formatNumber, formatQuantity, metricLabel, qualityLabel, queryString, toNumber } from "./format";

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
});
