import Can from "../Can";
import { patch, post } from "../api";
import { formatDate, formatDateTime, formatNumber, toNumber } from "../format";
import { useAction, useFields } from "../hooks";
import type { Delivery, PurchaseOrder } from "../types";
import { Badge, Card, ErrorBanner, Field, Missing, StatusBadge, SuccessBanner, DataTable } from "../ui";

const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

function PlanForm({ orders, onDone }: { orders: PurchaseOrder[]; onDone: () => void }) {
  const form = useFields({ orderId: "", quantity: "", expectedOn: "", carrier: "", trackingReference: "" });
  const action = useAction();
  const receivable = orders.filter((order) => order.status === "SENT" || order.status === "PARTIALLY_RECEIVED");

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const { orderId, quantity, expectedOn, carrier, trackingReference } = form.values;
    const body = {
      quantity: toNumber(quantity),
      expectedOn: expectedOn || undefined,
      carrier: carrier || undefined,
      trackingReference: trackingReference || undefined,
    };
    if (
      await action.run(() => post(`/procurement/purchase-orders/${orderId}/deliveries`, body), "Livraison planifiée")
    ) {
      form.reset();
      onDone();
    }
  }

  return (
    <Can role="PURCHASING">
      <form onSubmit={submit} className="form-grid">
        <h3>Planifier une livraison</h3>
        <Field label="Commande">
          <select {...form.bind("orderId")} required>
            <option value="">Choisir…</option>
            {receivable.map((order) => (
              <option key={order.id} value={order.id}>
                N° {order.id} — {order.supplierName} — {order.productReference}
                {order.expectedDeliveryOn ? ` (prévue le ${formatDate(order.expectedDeliveryOn)})` : ""}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Quantité annoncée">
          <input {...form.bind("quantity")} inputMode="decimal" required />
        </Field>
        <Field label="Date prévue (par défaut : celle de la commande)">
          <input type="date" {...form.bind("expectedOn")} />
        </Field>
        <Field label="Transporteur">
          <input {...form.bind("carrier")} maxLength={100} />
        </Field>
        <Field label="N° de suivi">
          <input {...form.bind("trackingReference")} maxLength={100} />
        </Field>
        <div className="form-actions">
          <button disabled={action.busy}>Planifier</button>
        </div>
        <ErrorBanner error={action.error} />
        <SuccessBanner message={action.done} />
      </form>
    </Can>
  );
}

export default function DeliveriesCard({
  orders,
  deliveries,
  onChanged,
}: {
  orders: PurchaseOrder[];
  deliveries: Delivery[];
  onChanged: () => void;
}) {
  const action = useAction();

  async function run(delivery: Delivery, step: "ship" | "cancel") {
    if (step === "cancel" && !window.confirm(`Annuler la livraison ${delivery.id} ?`)) {
      return;
    }
    const message = step === "ship" ? `Livraison ${delivery.id} expédiée` : `Livraison ${delivery.id} annulée`;
    if (await action.run(() => patch(`/procurement/deliveries/${delivery.id}/${step}`), message)) {
      onChanged();
    }
  }

  async function reschedule(delivery: Delivery) {
    const answer = window.prompt("Nouvelle date prévue (AAAA-MM-JJ)", delivery.expectedOn);
    if (answer === null) {
      return;
    }
    if (!DATE_PATTERN.test(answer.trim())) {
      window.alert("Format de date attendu : AAAA-MM-JJ");
      return;
    }
    const ok = await action.run(
      () => patch(`/procurement/deliveries/${delivery.id}/reschedule`, { expectedOn: answer.trim() }),
      `Livraison ${delivery.id} replanifiée`,
    );
    if (ok) {
      onChanged();
    }
  }

  return (
    <Card title="Suivi des livraisons">
      <DataTable>
        <thead>
          <tr>
            <th>N°</th>
            <th>Commande</th>
            <th>Fournisseur</th>
            <th className="num">Quantité</th>
            <th>Transport</th>
            <th>Prévue le</th>
            <th>Statut</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {deliveries.map((delivery) => (
            <tr key={delivery.id}>
              <td>{delivery.id}</td>
              <td>
                {delivery.purchaseOrderId} — {delivery.productReference}
              </td>
              <td>{delivery.supplierName}</td>
              <td className="num">
                {formatNumber(delivery.quantity)} {delivery.unit}
              </td>
              <td className="muted">
                {delivery.carrier ?? ""} {delivery.trackingReference ? `(${delivery.trackingReference})` : ""}
              </td>
              <td>
                {formatDate(delivery.expectedOn)}{" "}
                {delivery.late && <Badge tone="danger">En retard de {delivery.delayDays} j</Badge>}
                {delivery.status === "DELIVERED" && delivery.delayDays > 0 && (
                  <Badge tone="warn">Livrée avec {delivery.delayDays} j de retard</Badge>
                )}
                {delivery.deliveredAt && <span className="muted"> {formatDateTime(delivery.deliveredAt)}</span>}
              </td>
              <td>
                <StatusBadge status={delivery.status} />
              </td>
              <td>
                {(delivery.status === "PLANNED" || delivery.status === "IN_TRANSIT") && (
                  <div className="toolbar">
                    {delivery.status === "PLANNED" && (
                      <Can role="PURCHASING">
                        <button disabled={action.busy} onClick={() => void run(delivery, "ship")}>
                          Expédiée
                        </button>
                      </Can>
                    )}
                    <Can role="PURCHASING">
                      <button className="secondary" disabled={action.busy} onClick={() => void reschedule(delivery)}>
                        Replanifier
                      </button>
                    </Can>
                    <Can role="PURCHASING">
                      <button className="secondary" disabled={action.busy} onClick={() => void run(delivery, "cancel")}>
                        Annuler
                      </button>
                    </Can>
                  </div>
                )}
              </td>
            </tr>
          ))}
          {deliveries.length === 0 && (
            <tr>
              <td colSpan={8} className="muted">
                Aucune livraison planifiée. <Missing note="Planifiez une livraison pour une commande envoyée" />
              </td>
            </tr>
          )}
        </tbody>
      </DataTable>
      <p className="muted">
        La réception d'une livraison (bouton « Réception » d'une commande, en choisissant la livraison) la passe à «
        Livrée » et met à jour le stock.
      </p>
      <ErrorBanner error={action.error} />
      <SuccessBanner message={action.done} />
      <PlanForm orders={orders} onDone={onChanged} />
    </Card>
  );
}
