import type { HistoryPoint } from "./types";

export interface TrendPoint {
  time: number;
  value: number;
  label: string;
}

export interface TrendGeometry {
  path: string;
  dots: { x: number; y: number; point: TrendPoint }[];
  min: number;
  max: number;
  startTime: number;
  endTime: number;
}

// Une collecte sans valeur n'est jamais tracée comme un zéro : le point est simplement absent de la courbe.
export function toTrendPoints(points: HistoryPoint[]): TrendPoint[] {
  return points
    .filter((point): point is HistoryPoint & { value: number } => point.value !== null)
    .map((point) => ({ time: new Date(point.takenAt).getTime(), value: point.value, label: point.takenAt }))
    .sort((left, right) => left.time - right.time);
}

export function trendGeometry(
  points: TrendPoint[],
  width: number,
  height: number,
  padding: { left: number; right: number; top: number; bottom: number },
): TrendGeometry | null {
  if (points.length < 2) {
    return null;
  }
  const values = points.map((point) => point.value);
  let min = Math.min(...values);
  let max = Math.max(...values);
  if (min === max) {
    min -= 1;
    max += 1;
  }
  const startTime = points[0].time;
  const endTime = points[points.length - 1].time;
  const timeSpan = endTime - startTime || 1;
  const innerWidth = width - padding.left - padding.right;
  const innerHeight = height - padding.top - padding.bottom;
  const dots = points.map((point) => ({
    x: padding.left + ((point.time - startTime) / timeSpan) * innerWidth,
    y: padding.top + (1 - (point.value - min) / (max - min)) * innerHeight,
    point,
  }));
  const path = dots.map((dot, index) => `${index === 0 ? "M" : "L"}${dot.x.toFixed(1)} ${dot.y.toFixed(1)}`).join(" ");
  return { path, dots, min, max, startTime, endTime };
}
