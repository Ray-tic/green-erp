import { useState } from "react";
import { get } from "../api";
import { formatDateTime, queryString, statusLabel } from "../format";
import { useAsync } from "../hooks";
import type { AlertList } from "../types";
import { Badge, Card, ErrorBanner, Loading, StatusBadge, DataTable } from "../ui";

const TYPES = ["LOW_STOCK", "LATE_DELIVERY", "OVERDUE_INVOICE", "ENVIRONMENT"];

export default function AlertsPage() {
  const [type, setType] = useState("");
  const alerts = useAsync(() => get<AlertList>(`/analytics/alerts${queryString({ type })}`), [type]);
  const data = alerts.data;

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Alertes</h1>
          <p className="muted">
            {data
              ? `État au ${formatDateTime(data.generatedAt)} : lu en direct auprès des services`
              : "Lecture en cours"}
          </p>
        </div>
        <div className="toolbar">
          <select value={type} onChange={(event) => setType(event.target.value)} aria-label="Filtrer par type">
            <option value="">Tous les types</option>
            {TYPES.map((value) => (
              <option key={value} value={value}>
                {statusLabel(value)}
              </option>
            ))}
          </select>
          <button className="secondary" onClick={() => void alerts.reload()}>
            Actualiser
          </button>
        </div>
      </div>
      <ErrorBanner error={alerts.error} />
      <Loading loading={alerts.loading && !data} />
      {data && data.unavailableSources.length > 0 && (
        <p className="warning">
          Source(s) indisponible(s) : {data.unavailableSources.join(", ")}. Les alertes de ces services ne sont pas
          affichées : leur absence ne signifie pas qu'il n'y en a pas.
        </p>
      )}
      <Card title={`Alertes en cours (${data?.alerts.length ?? 0})`}>
        <DataTable>
          <thead>
            <tr>
              <th>Gravité</th>
              <th>Type</th>
              <th>Alerte</th>
              <th>Détail</th>
              <th>Source</th>
            </tr>
          </thead>
          <tbody>
            {data?.alerts.map((alert, index) => (
              <tr key={`${alert.type}-${alert.title}-${index}`}>
                <td>
                  <StatusBadge status={alert.severity} />
                </td>
                <td>
                  <Badge>{statusLabel(alert.type)}</Badge>
                </td>
                <td>{alert.title}</td>
                <td className="muted">{alert.detail}</td>
                <td className="muted">{alert.source}</td>
              </tr>
            ))}
            {data && data.alerts.length === 0 && (
              <tr>
                <td colSpan={5} className="muted">
                  Aucune alerte{data.unavailableSources.length > 0 ? " parmi les sources disponibles" : ""}.
                </td>
              </tr>
            )}
          </tbody>
        </DataTable>
      </Card>
    </>
  );
}
