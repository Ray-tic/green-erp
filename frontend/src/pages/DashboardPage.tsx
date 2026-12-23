import Can from "../Can";
import { useState } from "react";
import { download, get, post } from "../api";
import { formatDate, formatDateTime, formatNumber, metricLabel } from "../format";
import { useAction, useAsync } from "../hooks";
import type { Dashboard, DashboardSection, Kpi, ReportInfo } from "../types";
import { Card, ErrorBanner, Loading, Missing, StatusBadge, SuccessBanner, DataTable } from "../ui";
import SupplierComparisonCard from "./SupplierComparisonCard";
import TrendCard from "./TrendCard";

const HIDDEN_METRICS = new Set(["stock.threshold_by_product"]);

function KpiTable({ kpis }: { kpis: Kpi[] }) {
  const visible = kpis.filter((kpi) => !HIDDEN_METRICS.has(kpi.metric));
  if (visible.length === 0) {
    return <p className="muted">Aucun indicateur.</p>;
  }
  return (
    <DataTable>
      <thead>
        <tr>
          <th>Indicateur</th>
          <th>Détail</th>
          <th className="num">Valeur</th>
          <th>Unité</th>
          <th>Note</th>
        </tr>
      </thead>
      <tbody>
        {visible.map((kpi, index) => (
          <tr key={`${kpi.metric}-${kpi.dimension}-${index}`}>
            <td>{metricLabel(kpi.metric)}</td>
            <td>{kpi.dimension ?? ""}</td>
            <td className="num">{kpi.value === null ? <Missing note={kpi.note} /> : formatNumber(kpi.value)}</td>
            <td>{kpi.unit ?? ""}</td>
            <td className="muted">{kpi.note ?? ""}</td>
          </tr>
        ))}
      </tbody>
    </DataTable>
  );
}

function SectionCard({ section }: { section: DashboardSection }) {
  const period =
    section.periodFrom && section.periodTo
      ? section.periodFrom === section.periodTo
        ? `au ${formatDate(section.periodFrom)}`
        : `du ${formatDate(section.periodFrom)} au ${formatDate(section.periodTo)}`
      : null;
  return (
    <Card title={section.title} actions={<StatusBadge status={section.status} />}>
      <p className="meta">
        {section.source && <>Source : {section.source}</>}
        {period && <> · Période : {period}</>}
        {section.collectedAt && <> · Collecté le {formatDateTime(section.collectedAt)}</>}
      </p>
      {section.message && <p className={section.status === "UNAVAILABLE" ? "warning" : "muted"}>{section.message}</p>}
      {section.stale && (
        <p className="warning">
          Valeurs de la dernière collecte réussie ({formatDateTime(section.lastAvailableAt)}) : elles peuvent être
          dépassées.
        </p>
      )}
      {section.kpis.length > 0 && <KpiTable kpis={section.kpis} />}
    </Card>
  );
}

export default function DashboardPage() {
  const dashboard = useAsync(() => get<Dashboard>("/analytics/dashboard"), []);
  const refresh = useAction();
  const report = useAction();
  const [reportName, setReportName] = useState<string | null>(null);

  async function refreshData() {
    await refresh.run(async () => {
      await post("/analytics/snapshots/refresh");
      await dashboard.reload();
    }, "Données actualisées");
  }

  async function generateReport(format: "csv" | "pdf") {
    setReportName(null);
    await report.run(async () => {
      const created = await post<ReportInfo>("/analytics/reports");
      setReportName(await download(`/analytics/reports/${created.id}/download?format=${format}`, created.fileName));
    }, "Rapport généré");
  }

  const allKpis = dashboard.data?.sections.flatMap((section) => section.kpis) ?? [];
  const supplierKpis = dashboard.data?.sections.find((section) => section.section === "SUPPLIERS")?.kpis ?? [];

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Tableau de bord</h1>
          <p className="muted">
            {dashboard.data?.snapshotTakenAt
              ? `Dernière collecte : ${formatDateTime(dashboard.data.snapshotTakenAt)}`
              : "Aucune collecte enregistrée"}
          </p>
        </div>
        <div className="toolbar">
          <Can role="MANAGEMENT">
            <button onClick={refreshData} disabled={refresh.busy}>
              {refresh.busy ? "Collecte en cours…" : "Actualiser les données"}
            </button>
          </Can>
          <Can role="MANAGEMENT">
            <button className="secondary" onClick={() => void generateReport("csv")} disabled={report.busy}>
              {report.busy ? "Génération…" : "Rapport CSV du mois"}
            </button>
          </Can>
          <Can role="MANAGEMENT">
            <button className="secondary" onClick={() => void generateReport("pdf")} disabled={report.busy}>
              {report.busy ? "Génération…" : "Rapport PDF du mois"}
            </button>
          </Can>
        </div>
      </div>
      <ErrorBanner error={refresh.error ?? report.error ?? dashboard.error} />
      <SuccessBanner message={reportName ? `Rapport téléchargé : ${reportName}` : refresh.done} />
      <Loading loading={dashboard.loading && !dashboard.data} />
      <div className="grid">
        {dashboard.data?.sections.map((section) => <SectionCard key={section.section} section={section} />)}
      </div>
      {dashboard.data && allKpis.length > 0 && <SupplierComparisonCard kpis={supplierKpis} />}
      {dashboard.data && allKpis.length > 0 && <TrendCard kpis={allKpis} />}
      <p className="muted">
        « Non disponible » signale une valeur absente ou impossible à calculer : elle n'est jamais remplacée par un zéro.
      </p>
    </>
  );
}
