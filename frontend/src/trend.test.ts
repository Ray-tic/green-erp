import { describe, expect, it } from "vitest";
import { toTrendPoints, trendGeometry } from "./trend";
import type { HistoryPoint } from "./types";

const point = (takenAt: string, value: number | null): HistoryPoint => ({
  takenAt,
  dimension: null,
  value,
  unit: "kg",
  note: null,
});
const padding = { left: 10, right: 10, top: 10, bottom: 10 };

describe("trend", () => {
  it("drops collections without a value instead of drawing them as zero", () => {
    const points = toTrendPoints([
      point("2026-12-02T10:00:00Z", null),
      point("2026-12-03T10:00:00Z", 5),
      point("2026-12-01T10:00:00Z", 3),
    ]);

    expect(points.map((item) => item.value)).toEqual([3, 5]);
  });

  it("needs at least two points to draw a curve", () => {
    expect(trendGeometry(toTrendPoints([point("2026-12-01T10:00:00Z", 3)]), 200, 100, padding)).toBeNull();
  });

  it("maps the lowest value to the bottom and the highest to the top", () => {
    const geometry = trendGeometry(
      toTrendPoints([point("2026-12-01T00:00:00Z", 3), point("2026-12-03T00:00:00Z", 7)]),
      200,
      100,
      padding,
    );

    expect(geometry?.dots[0]).toMatchObject({ x: 10, y: 90 });
    expect(geometry?.dots[1]).toMatchObject({ x: 190, y: 10 });
    expect(geometry?.path.startsWith("M10.0 90.0 L190.0 10.0")).toBe(true);
  });

  it("keeps a flat series visible by widening the scale", () => {
    const geometry = trendGeometry(
      toTrendPoints([point("2026-12-01T00:00:00Z", 4), point("2026-12-02T00:00:00Z", 4)]),
      200,
      100,
      padding,
    );

    expect(geometry?.min).toBe(3);
    expect(geometry?.max).toBe(5);
    expect(geometry?.dots[0].y).toBe(50);
  });
});
