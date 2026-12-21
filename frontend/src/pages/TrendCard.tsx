import { useState } from "react";
import { get } from "../api";
import { formatDate, formatNumber, metricLabel, queryString } from "../format";
import { useAsync } from "../hooks";
import { toTrendPoints, trendGeometry } from "../trend";
import type { HistoryPoint, Kpi } from "../types";
import { Card, ErrorBanner, Field, Loading } from "../ui";

const HIDDEN_METRICS = new Set(["stock.threshold_by_product"]);
const PERIODS = [7, 30, 90];
const WIDTH = 640;
const HEIGHT = 220;
const PADDING = { left: 56, right: 16, top: 16, bottom: 28 };

interface Option {
  key: string;
  metric: string;
  dimension: string | null;
  label: string;
}

function optionsFrom(kpis: Kpi[]): Option[] {
  const seen = new Map<string, Option>();
  for (const kpi of kpis) {
    if (kpi.value === null || HIDDEN_METRICS.has(kpi.metric)) {
      continue;
    }
    const key = `${kpi.metric}|${kpi.dimension ?? ""}`;
    if (!seen.has(key)) {
      seen.set(key, {
        key,
        metric: kpi.metric,
        dimension: kpi.dimension,
        label: kpi.dimension ? `${metricLabel(kpi.metric)} — ${kpi.dimension}` : metricLabel(kpi.metric),
      });
    }
  }
  return [...seen.values()].sort((left, right) => left.label.localeCompare(right.label, "fr"));
}

function isoDaysAgo(days: number): string {
  const date = new Date();
  date.setDate(date.getDate() - days);
  return date.toISOString().slice(0, 10);
}

export default function TrendCard({ kpis }: { kpis: Kpi[] }) {
  const options = optionsFrom(kpis);
  const [selected, setSelected] = useState("");
  const [days, setDays] = useState(30);
  const option = options.find((item) => item.key === selected) ?? options[0];

  const history = useAsync(
    () =>
      option
        ? get<HistoryPoint[]>(
            `/analytics/kpis/history${queryString({ metric: option.metric, dimension: option.dimension, from: isoDaysAgo(days) })}`,
          )
        : Promise.resolve([] as HistoryPoint[]),
    [option?.key, days],
  );

  const points = toTrendPoints(history.data ?? []);
  const withoutValue = (history.data?.length ?? 0) - points.length;
  const geometry = trendGeometry(points, WIDTH, HEIGHT, PADDING);
  const unit = history.data?.find((point) => point.unit)?.unit ?? "";

  return (
    <Card title="Évolution des indicateurs">
      <div className="form-grid">
        <Field label="Indicateur">
          <select value={option?.key ?? ""} onChange={(event) => setSelected(event.target.value)}>
            {options.map((item) => (
              <option key={item.key} value={item.key}>
                {item.label}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Période">
          <select value={days} onChange={(event) => setDays(Number(event.target.value))}>
            {PERIODS.map((value) => (
              <option key={value} value={value}>
                {value} derniers jours
              </option>
            ))}
          </select>
        </Field>
      </div>
      <ErrorBanner error={history.error} />
      <Loading loading={history.loading && !history.data} />
      {!option && <p className="muted">Aucun indicateur chiffré : actualisez les données.</p>}
      {option && !geometry && !history.loading && (
        <p className="muted">
          Au moins deux collectes avec une valeur sont nécessaires pour tracer une évolution ({points.length} sur la
          période). Chaque actualisation des données ajoute un point.
        </p>
      )}
      {geometry && (
        <svg
          viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
          role="img"
          aria-label={`Évolution : ${option?.label}`}
          style={{ width: "100%", maxWidth: WIDTH }}
        >
          {[0, 0.5, 1].map((ratio) => {
            const y = PADDING.top + ratio * (HEIGHT - PADDING.top - PADDING.bottom);
            const value = geometry.max - ratio * (geometry.max - geometry.min);
            return (
              <g key={ratio}>
                <line x1={PADDING.left} x2={WIDTH - PADDING.right} y1={y} y2={y} stroke="var(--border)" />
                <text x={PADDING.left - 6} y={y + 4} textAnchor="end" fontSize="11" fill="var(--muted)">
                  {formatNumber(value)}
                </text>
              </g>
            );
          })}
          <text x={PADDING.left} y={HEIGHT - 8} fontSize="11" fill="var(--muted)">
            {formatDate(new Date(geometry.startTime).toISOString())}
          </text>
          <text x={WIDTH - PADDING.right} y={HEIGHT - 8} textAnchor="end" fontSize="11" fill="var(--muted)">
            {formatDate(new Date(geometry.endTime).toISOString())}
          </text>
          <path d={geometry.path} fill="none" stroke="var(--primary)" strokeWidth="2" />
          {geometry.dots.map((dot) => (
            <circle key={dot.point.time} cx={dot.x} cy={dot.y} r="3.5" fill="var(--primary)">
              <title>
                {formatDate(dot.point.label)} : {formatNumber(dot.point.value)} {unit}
              </title>
            </circle>
          ))}
        </svg>
      )}
      {geometry && unit && <p className="muted">Unité : {unit}</p>}
      {withoutValue > 0 && (
        <p className="muted">
          {withoutValue} collecte(s) sans valeur ne sont pas tracées : une valeur absente n'est jamais représentée par
          un zéro.
        </p>
      )}
    </Card>
  );
}
