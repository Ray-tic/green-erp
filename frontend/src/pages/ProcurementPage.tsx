import Can from "../Can";
import { useState } from "react";
import { get, patch, post } from "../api";
import { formatDate, formatDateTime, formatNumber, formatQuantity, qualityLabel, queryString, toNumber } from "../format";
import { useAction, useAsync, useFields } from "../hooks";
import type { Comparison, Delivery, Offer, PurchaseOrder, PurchaseRequest, Supplier, Warehouse } from "../types";
import { Badge, Card, ErrorBanner, Field, Loading, Missing, StatusBadge, SuccessBanner, DataTable } from "../ui";
import DeliveriesCard from "./DeliveriesCard";
import ProvenanceCard from "./ProvenanceCard";
import SupplierEvaluationCard from "./SupplierEvaluationCard";

function OfferForm({ request, suppliers, onDone }: { request: PurchaseRequest; suppliers: Supplier[]; onDone: () => void }) {
  const form = useFields({
    supplierId: "",
    unitPrice: "",
    currency: "EUR",
    leadTimeDays: "",
    originCountry: "",
    transportMode: "ROAD",
    co2ePerUnitKg: "",
    dataQuality: "",
    validUntil: "",
  });
  const action = useAction();

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const { values } = form;
    const body = {
      supplierId: Number(values.supplierId),
      unitPrice: toNumber(values.unitPrice),
      currency: values.currency.toUpperCase(),
      leadTimeDays: toNumber(values.leadTimeDays),
      originCountry: values.originCountry,
      transportMode: values.transportMode,
      co2ePerUnitKg: toNumber(values.co2ePerUnitKg),
      dataQuality: values.dataQuality || undefined,
      validUntil: values.validUntil || undefined,
    };
    if (await action.run(() => post(`/procurement/purchase-requests/${request.id}/offers`, body), "Offre enregistrée")) {
      form.reset();
      onDone();
    }
  }

  return (
    <Can role="PURCHASING">
      <form onSubmit={submit} className="form-grid">
        <h3>Ajouter une offre</h3>
        <Field label="Fournisseur">
          <select {...form.bind("supplierId")} required>
            <option value="">Choisir…</option>
            {suppliers.filter((s) => s.active).map((supplier) => (
              <option key={supplier.id} value={supplier.id}>
                {supplier.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label={`Prix unitaire (par ${request.unit})`}>
          <input {...form.bind("unitPrice")} inputMode="decimal" required />
        </Field>
        <Field label="Devise">
          <input {...form.bind("currency")} maxLength={3} required />
        </Field>
        <Field label="Délai (jours)">
          <input {...form.bind("leadTimeDays")} inputMode="numeric" required />
        </Field>
        <Field label="Pays d'origine">
          <input {...form.bind("originCountry")} required />
        </Field>
        <Field label="Transport">
          <select {...form.bind("transportMode")}>
            <option value="ROAD">Route</option>
            <option value="SEA">Mer</option>
            <option value="AIR">Air</option>
            <option value="RAIL">Rail</option>
          </select>
        </Field>
        <Field label="CO₂e par unité (kg), si connu">
          <input {...form.bind("co2ePerUnitKg")} inputMode="decimal" />
        </Field>
        <Field label="Fiabilité du CO₂e">
          <select {...form.bind("dataQuality")}>
            <option value="">Aucune donnée</option>
            <option value="DECLARED">Déclaré</option>
            <option value="ESTIMATED">Estimé</option>
            <option value="VERIFIED">Vérifié</option>
          </select>
        </Field>
        <Field label="Valable jusqu'au">
          <input type="date" {...form.bind("validUntil")} />
        </Field>
        <div className="form-actions">
          <button disabled={action.busy}>Enregistrer l'offre</button>
        </div>
        <ErrorBanner error={action.error} />
        <SuccessBanner message={action.done} />
      </form>
    </Can>
  );
}

function OfferComparison({
  request,
  warehouses,
  version,
  onChanged,
}: {
  request: PurchaseRequest;
  warehouses: Warehouse[];
  version: number;
  onChanged: () => void;
}) {
  const weights = useFields({ priceWeight: "0.5", leadTimeWeight: "0.3", environmentWeight: "0.2" });
  const [applied, setApplied] = useState({ priceWeight: "0.5", leadTimeWeight: "0.3", environmentWeight: "0.2" });
  const [warehouseId, setWarehouseId] = useState("");
  const comparison = useAsync(
    () =>
      get<Comparison>(`/procurement/purchase-requests/${request.id}/offers/comparison${queryString(applied)}`),
    [request.id, request.status, applied, version],
  );
  const order = useAction();

  async function orderFrom(offer: Offer) {
    const ok = await order.run(
      () => post("/procurement/purchase-orders", { offerId: offer.id, destinationWarehouseId: Number(warehouseId) }),
      `Commande passée auprès de ${offer.supplierName}`,
    );
    if (ok) {
      onChanged();
      await comparison.reload();
    }
  }

  const canOrder = request.status === "VALIDATED";
  return (
    <>
      <h3>Comparaison des offres</h3>
      <form
        className="form-inline"
        onSubmit={(event) => {
          event.preventDefault();
          setApplied({ ...weights.values });
        }}
      >
        <Field label="Poids du prix">
          <input {...weights.bind("priceWeight")} inputMode="decimal" size={4} />
        </Field>
        <Field label="Poids du délai">
          <input {...weights.bind("leadTimeWeight")} inputMode="decimal" size={4} />
        </Field>
        <Field label="Poids de l'environnement">
          <input {...weights.bind("environmentWeight")} inputMode="decimal" size={4} />
        </Field>
        <button className="secondary">Comparer</button>
      </form>
      {canOrder && (
        <Field label="Entrepôt de destination de la commande">
          <select value={warehouseId} onChange={(event) => setWarehouseId(event.target.value)}>
            <option value="">Choisir…</option>
            {warehouses.filter((w) => w.active).map((warehouse) => (
              <option key={warehouse.id} value={warehouse.id}>
                {warehouse.code} — {warehouse.name}
              </option>
            ))}
          </select>
        </Field>
      )}
      <ErrorBanner error={comparison.error ?? order.error} />
      <SuccessBanner message={order.done} />
      <Loading loading={comparison.loading && !comparison.data} />
      {comparison.data && comparison.data.entries.length === 0 && <p className="muted">Aucune offre enregistrée.</p>}
      {comparison.data && comparison.data.entries.length > 0 && (
        <DataTable>
          <thead>
            <tr>
              <th>Rang</th>
              <th>Fournisseur</th>
              <th className="num">Prix unitaire</th>
              <th className="num">Total</th>
              <th className="num">Délai</th>
              <th>Origine</th>
              <th>CO₂e par unité</th>
              <th className="num">Score</th>
              <th>Critères</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {comparison.data.entries.map((entry) => (
              <tr key={entry.offer.id}>
                <td>{entry.rank}</td>
                <td>{entry.offer.supplierName}</td>
                <td className="num">
                  {formatNumber(entry.offer.unitPrice)} {entry.offer.currency}
                </td>
                <td className="num">
                  {formatNumber(entry.totalPrice)} {entry.offer.currency}
                </td>
                <td className="num">{entry.offer.leadTimeDays} j</td>
                <td>
                  {entry.offer.originCountry} · {entry.offer.transportMode}
                </td>
                <td>
                  {entry.offer.co2ePerUnitKg === null ? (
                    <Missing note="Le fournisseur n'a fourni aucune donnée environnementale" />
                  ) : (
                    <>
                      {formatNumber(entry.offer.co2ePerUnitKg)} kg <Badge>{qualityLabel(entry.offer.dataQuality)}</Badge>
                    </>
                  )}
                </td>
                <td className="num">{formatNumber(entry.weightedScore)}</td>
                <td>
                  {entry.missingCriteria.includes("ENVIRONMENT") && <Badge tone="warn">CO₂e non pris en compte</Badge>}
                  {entry.offer.status === "SELECTED" && <Badge tone="ok">Retenue</Badge>}
                </td>
                <td>
                  {canOrder && entry.offer.status === "SUBMITTED" && (
                    <Can role="PURCHASING">
                      <button disabled={!warehouseId || order.busy} onClick={() => void orderFrom(entry.offer)}>
                        Commander
                      </button>
                    </Can>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </DataTable>
      )}
      <p className="muted">
        Une donnée CO₂e absente n'est pas comptée comme zéro : le critère environnemental est alors ignoré pour cette
        offre et le score repose sur le prix et le délai.
      </p>
    </>
  );
}

function RequestsCard({
  requests,
  selectedId,
  onSelect,
  onChanged,
}: {
  requests: PurchaseRequest[];
  selectedId: number | null;
  onSelect: (id: number) => void;
  onChanged: () => void;
}) {
  const action = useAction();

  async function change(id: number, step: "validate" | "cancel", message: string) {
    if (await action.run(() => patch(`/procurement/purchase-requests/${id}/${step}`), message)) {
      onChanged();
    }
  }

  return (
    <Card title="Demandes d'achat">
      <ErrorBanner error={action.error} />
      <SuccessBanner message={action.done} />
      <DataTable>
        <thead>
          <tr>
            <th>N°</th>
            <th>Produit</th>
            <th className="num">Quantité</th>
            <th>Statut</th>
            <th>Origine</th>
            <th>Créée le</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {requests.map((request) => (
            <tr key={request.id} className={request.id === selectedId ? "selected" : undefined}>
              <td>{request.id}</td>
              <td>
                {request.productReference} — {request.productName}
              </td>
              <td className="num">{formatQuantity(request.requestedQuantity, request.unit)}</td>
              <td>
                <StatusBadge status={request.status} />
              </td>
              <td className="muted">{request.reason ?? request.createdBy}</td>
              <td>{formatDateTime(request.createdAt)}</td>
              <td className="row-actions">
                <button className="secondary" onClick={() => onSelect(request.id)}>
                  Offres
                </button>
                {request.status === "PENDING_VALIDATION" && (
                  <Can role="PURCHASING">
                    <button onClick={() => void change(request.id, "validate", `Demande ${request.id} validée`)}>
                      Valider
                    </button>
                  </Can>
                )}
                {(request.status === "PENDING_VALIDATION" || request.status === "VALIDATED") && (
                  <Can role="PURCHASING">
                    <button className="danger" onClick={() => void change(request.id, "cancel", `Demande ${request.id} annulée`)}>
                      Annuler
                    </button>
                  </Can>
                )}
              </td>
            </tr>
          ))}
          {requests.length === 0 && (
            <tr>
              <td colSpan={7} className="muted">
                Aucune demande. Elles sont créées automatiquement quand le stock d'un produit passe sous son seuil.
              </td>
            </tr>
          )}
        </tbody>
      </DataTable>
    </Card>
  );
}

function ReceptionForm({
  order,
  deliveries,
  onDone,
}: {
  order: PurchaseOrder;
  deliveries: Delivery[];
  onDone: () => void;
}) {
  const form = useFields({ quantity: "", clientReference: "", deliveryId: "", lotReference: "" });
  const activeDeliveries = deliveries.filter(
    (delivery) => delivery.purchaseOrderId === order.id && (delivery.status === "PLANNED" || delivery.status === "IN_TRANSIT"),
  );
  const action = useAction();

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const body = {
      quantity: toNumber(form.values.quantity),
      clientReference: form.values.clientReference || undefined,
      deliveryId: form.values.deliveryId ? Number(form.values.deliveryId) : undefined,
      lotReference: form.values.lotReference || undefined,
    };
    if (await action.run(() => post(`/procurement/purchase-orders/${order.id}/receptions`, body), "Réception enregistrée")) {
      form.reset();
      onDone();
    }
  }

  return (
    <Can role="PURCHASING">
      <form onSubmit={submit} className="form-inline">
        <Field label={`Quantité reçue (reste ${formatNumber(order.quantity - order.receivedQuantity)} ${order.unit})`}>
          <input {...form.bind("quantity")} inputMode="decimal" required size={8} />
        </Field>
        <Field label="N° de bon de livraison (évite les doublons)">
          <input {...form.bind("clientReference")} maxLength={100} />
        </Field>
        <Field label="Livraison concernée">
          <select {...form.bind("deliveryId")}>
            <option value="">Aucune</option>
            {activeDeliveries.map((delivery) => (
              <option key={delivery.id} value={delivery.id}>
                N° {delivery.id} — {formatNumber(delivery.quantity)} {delivery.unit}, prévue le {formatDate(delivery.expectedOn)}
              </option>
            ))}
          </select>
        </Field>
        <Field label="N° de lot (traçabilité)">
          <input {...form.bind("lotReference")} maxLength={100} />
        </Field>
        <button disabled={action.busy}>Réceptionner</button>
        <ErrorBanner error={action.error} />
        <SuccessBanner message={action.done} />
      </form>
    </Can>
  );
}

function OrdersCard({
  orders,
  deliveries,
  onChanged,
}: {
  orders: PurchaseOrder[];
  deliveries: Delivery[];
  onChanged: () => void;
}) {
  const action = useAction();
  const [receivingId, setReceivingId] = useState<number | null>(null);

  async function change(id: number, step: "send" | "cancel", message: string) {
    if (await action.run(() => patch(`/procurement/purchase-orders/${id}/${step}`), message)) {
      onChanged();
    }
  }

  return (
    <Card title="Commandes d'achat">
      <ErrorBanner error={action.error} />
      <SuccessBanner message={action.done} />
      <DataTable>
        <thead>
          <tr>
            <th>N°</th>
            <th>Fournisseur</th>
            <th>Produit</th>
            <th className="num">Commandé</th>
            <th className="num">Reçu</th>
            <th className="num">Montant</th>
            <th>CO₂e</th>
            <th>Livraison prévue</th>
            <th>Statut</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {orders.map((order) => (
            <tr key={order.id}>
              <td>{order.id}</td>
              <td>{order.supplierName}</td>
              <td>{order.productReference}</td>
              <td className="num">{formatQuantity(order.quantity, order.unit)}</td>
              <td className="num">{formatNumber(order.receivedQuantity)}</td>
              <td className="num">
                {formatNumber(order.totalPrice)} {order.currency}
              </td>
              <td>
                {order.co2ePerUnitKg === null ? (
                  <Missing note="Aucune donnée environnementale dans l'offre retenue" />
                ) : (
                  <>
                    {formatNumber(order.co2ePerUnitKg)} kg/{order.unit} <Badge>{qualityLabel(order.dataQuality)}</Badge>
                  </>
                )}
              </td>
              <td>
                {order.expectedDeliveryOn ? (
                  formatDate(order.expectedDeliveryOn)
                ) : (
                  <Missing note="La date prévue est calculée à l'envoi de la commande" />
                )}
              </td>
              <td>
                <StatusBadge status={order.status} />
              </td>
              <td className="row-actions">
                {order.status === "CREATED" && (
                  <Can role="PURCHASING">
                    <button onClick={() => void change(order.id, "send", `Commande ${order.id} envoyée`)}>Envoyer</button>
                  </Can>
                )}
                {(order.status === "SENT" || order.status === "PARTIALLY_RECEIVED") && (
                  <Can role="PURCHASING">
                    <button className="secondary" onClick={() => setReceivingId(receivingId === order.id ? null : order.id)}>
                      Réception
                    </button>
                  </Can>
                )}
                {(order.status === "CREATED" || order.status === "SENT") && (
                  <Can role="PURCHASING">
                    <button className="danger" onClick={() => void change(order.id, "cancel", `Commande ${order.id} annulée`)}>
                      Annuler
                    </button>
                  </Can>
                )}
              </td>
            </tr>
          ))}
          {orders.length === 0 && (
            <tr>
              <td colSpan={10} className="muted">
                Aucune commande.
              </td>
            </tr>
          )}
        </tbody>
      </DataTable>
      {orders.filter((order) => order.id === receivingId).map((order) => (
        <ReceptionForm
          key={order.id}
          order={order}
          deliveries={deliveries}
          onDone={() => {
            setReceivingId(null);
            onChanged();
          }}
        />
      ))}
    </Card>
  );
}

function SuppliersCard({ suppliers, onChanged }: { suppliers: Supplier[]; onChanged: () => void }) {
  const form = useFields({ name: "", country: "", email: "" });
  const action = useAction();

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const body = { ...form.values, email: form.values.email || undefined };
    if (await action.run(() => post("/procurement/suppliers", body), "Fournisseur créé")) {
      form.reset();
      onChanged();
    }
  }

  return (
    <Card title="Fournisseurs">
      <DataTable>
        <thead>
          <tr>
            <th>Nom</th>
            <th>Pays</th>
            <th>E-mail</th>
          </tr>
        </thead>
        <tbody>
          {suppliers.map((supplier) => (
            <tr key={supplier.id}>
              <td>{supplier.name}</td>
              <td>{supplier.country}</td>
              <td className="muted">{supplier.email ?? ""}</td>
            </tr>
          ))}
        </tbody>
      </DataTable>
      <Can role="PURCHASING">
        <form onSubmit={submit} className="form-inline">
          <Field label="Nom">
            <input {...form.bind("name")} required maxLength={150} />
          </Field>
          <Field label="Pays">
            <input {...form.bind("country")} required maxLength={80} />
          </Field>
          <Field label="E-mail">
            <input type="email" {...form.bind("email")} />
          </Field>
          <button className="secondary" disabled={action.busy}>Ajouter</button>
        </form>
      </Can>
      <ErrorBanner error={action.error} />
      <SuccessBanner message={action.done} />
    </Card>
  );
}

export default function ProcurementPage() {
  const requests = useAsync(() => get<PurchaseRequest[]>("/procurement/purchase-requests"), []);
  const orders = useAsync(() => get<PurchaseOrder[]>("/procurement/purchase-orders"), []);
  const suppliers = useAsync(() => get<Supplier[]>("/procurement/suppliers"), []);
  const deliveries = useAsync(() => get<Delivery[]>("/procurement/deliveries"), []);
  const warehouses = useAsync(() => get<Warehouse[]>("/core/warehouses"), []);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [offersVersion, setOffersVersion] = useState(0);

  const selected = requests.data?.find((request) => request.id === selectedId) ?? null;
  const reloadRequestsAndOrders = () => {
    void requests.reload();
    void orders.reload();
    void deliveries.reload();
  };

  return (
    <>
      <div className="page-header">
        <h1>Approvisionnement</h1>
      </div>
      <ErrorBanner error={requests.error ?? orders.error ?? suppliers.error ?? warehouses.error ?? deliveries.error} />
      <Loading loading={requests.loading && !requests.data} />
      <RequestsCard
        requests={requests.data ?? []}
        selectedId={selectedId}
        onSelect={setSelectedId}
        onChanged={reloadRequestsAndOrders}
      />
      {selected && (
        <Card title={`Demande ${selected.id} : ${selected.productReference} (${formatQuantity(selected.requestedQuantity, selected.unit)})`}>
          {selected.status === "PENDING_VALIDATION" ? (
            <p className="muted">Validez la demande pour pouvoir enregistrer et comparer des offres.</p>
          ) : (
            <OfferComparison
              request={selected}
              warehouses={warehouses.data ?? []}
              version={offersVersion}
              onChanged={reloadRequestsAndOrders}
            />
          )}
          {selected.status === "VALIDATED" && (
            <OfferForm
              request={selected}
              suppliers={suppliers.data ?? []}
              onDone={() => setOffersVersion((current) => current + 1)}
            />
          )}
        </Card>
      )}
      <OrdersCard orders={orders.data ?? []} deliveries={deliveries.data ?? []} onChanged={reloadRequestsAndOrders} />
      <DeliveriesCard orders={orders.data ?? []} deliveries={deliveries.data ?? []} onChanged={reloadRequestsAndOrders} />
      <SuppliersCard suppliers={suppliers.data ?? []} onChanged={() => void suppliers.reload()} />
      <SupplierEvaluationCard suppliers={suppliers.data ?? []} orders={orders.data ?? []} />
      <ProvenanceCard />
    </>
  );
}
