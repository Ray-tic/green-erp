import Can from "../Can";
import { patch } from "../api";
import { formatDate, formatDateTime, formatMoney, formatNumber } from "../format";
import { useAction } from "../hooks";
import type { Invoice, PageResponse } from "../types";
import { Badge, Card, ErrorBanner, StatusBadge, SuccessBanner, DataTable } from "../ui";

export default function InvoicesCard({
  invoices,
  onChanged,
}: {
  invoices: PageResponse<Invoice> | null;
  onChanged: () => void;
}) {
  const action = useAction();

  async function run(invoice: Invoice, step: "pay" | "cancel") {
    const question =
      step === "cancel"
        ? `Annuler la facture ${invoice.number} ? Elle ne pourra plus être payée.`
        : `Enregistrer le paiement de la facture ${invoice.number} (${formatMoney(invoice.totalAmount, invoice.currency)}) ?`;
    if (!window.confirm(question)) {
      return;
    }
    const message = step === "pay" ? `Facture ${invoice.number} payée` : `Facture ${invoice.number} annulée`;
    if (await action.run(() => patch(`/core/invoices/${invoice.id}/${step}`), message)) {
      onChanged();
    }
  }

  return (
    <Card title="Factures">
      <DataTable>
        <thead>
          <tr>
            <th>Numéro</th>
            <th>Commande</th>
            <th>Client</th>
            <th>Émise le</th>
            <th>Échéance</th>
            <th className="num">Montant</th>
            <th>Statut</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {invoices?.content.map((invoice) => (
            <tr key={invoice.id}>
              <td
                title={invoice.lines
                  .map((line) => `${line.productReference} × ${formatNumber(line.quantity)}`)
                  .join(" · ")}
              >
                {invoice.number}
              </td>
              <td>{invoice.orderNumber}</td>
              <td>{invoice.customerName}</td>
              <td className="muted">{formatDate(invoice.issuedOn)}</td>
              <td className="muted">{formatDate(invoice.dueOn)}</td>
              <td className="num">{formatMoney(invoice.totalAmount, invoice.currency)}</td>
              <td>
                <StatusBadge status={invoice.status} /> {invoice.overdue && <Badge tone="danger">En retard</Badge>}
                {invoice.paidAt && <span className="muted"> {formatDateTime(invoice.paidAt)}</span>}
              </td>
              <td>
                {invoice.status === "ISSUED" && (
                  <div className="toolbar">
                    <Can role="SALES">
                      <button disabled={action.busy} onClick={() => void run(invoice, "pay")}>
                        Marquer payée
                      </button>
                    </Can>
                    <Can role="SALES">
                      <button className="secondary" disabled={action.busy} onClick={() => void run(invoice, "cancel")}>
                        Annuler
                      </button>
                    </Can>
                  </div>
                )}
              </td>
            </tr>
          ))}
          {(invoices?.content.length ?? 0) === 0 && (
            <tr>
              <td colSpan={8} className="muted">
                Aucune facture : facturez une commande livrée depuis le tableau des commandes.
              </td>
            </tr>
          )}
        </tbody>
      </DataTable>
      <ErrorBanner error={action.error} />
      <SuccessBanner message={action.done} />
    </Card>
  );
}
