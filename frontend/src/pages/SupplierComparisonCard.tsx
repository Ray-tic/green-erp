import { formatNumber } from "../format";
import { pivotSuppliers, SUPPLIER_COLUMNS } from "../suppliers";
import type { Kpi } from "../types";
import { Card, Missing, DataTable } from "../ui";

export default function SupplierComparisonCard({ kpis }: { kpis: Kpi[] }) {
  const rows = pivotSuppliers(kpis);
  return (
    <Card title="Comparaison des fournisseurs">
      {rows.length === 0 ? (
        <p className="muted">Aucune donnée fournisseur : actualisez les données une fois des offres saisies.</p>
      ) : (
        <DataTable>
          <thead>
            <tr>
              <th>Fournisseur</th>
              {SUPPLIER_COLUMNS.map((column) => (
                <th key={column.metric} className="num">
                  {column.label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.supplier}>
                <td>{row.supplier}</td>
                {SUPPLIER_COLUMNS.map((column) => {
                  const kpi = row.values[column.metric];
                  return (
                    <td key={column.metric} className="num">
                      {kpi && kpi.value !== null ? formatNumber(kpi.value) : <Missing note={kpi?.note} />}
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </DataTable>
      )}
      <p className="muted">
        Classement par note d'évaluation. Les critères sans donnée sont affichés « Non disponible » et ne comptent pas
        comme zéro ; le détail des critères est dans la page Approvisionnement.
      </p>
    </Card>
  );
}
