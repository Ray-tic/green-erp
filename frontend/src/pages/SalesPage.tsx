import Can from "../Can";
import { useState } from "react";
import { get, patch, post, put } from "../api";
import { formatDateTime, formatMoney, formatNumber, queryString, toNumber } from "../format";
import { useAction, useAsync, useFields } from "../hooks";
import type { Customer, Invoice, PageResponse, Product, SalesOrder, SalesOrderStatus, Warehouse } from "../types";
import { Card, ErrorBanner, Field, Loading, StatusBadge, SuccessBanner, DataTable } from "../ui";
import InvoicesCard from "./InvoicesCard";

interface LineDraft {
  productId: string;
  quantity: string;
  unitPrice: string;
}

const EMPTY_LINE: LineDraft = { productId: "", quantity: "", unitPrice: "" };
const STATUS_FILTERS: SalesOrderStatus[] = ["DRAFT", "CONFIRMED", "DELIVERED", "CANCELLED"];

function draftTotal(lines: LineDraft[]): number {
  return lines.reduce((sum, line) => sum + (toNumber(line.quantity) ?? 0) * (toNumber(line.unitPrice) ?? 0), 0);
}

function OrderForm({
  customers,
  warehouses,
  products,
  editing,
  onDone,
  onCancelEdit,
}: {
  customers: Customer[];
  warehouses: Warehouse[];
  products: Product[];
  editing: SalesOrder | null;
  onDone: () => void;
  onCancelEdit: () => void;
}) {
  const form = useFields({
    customerId: editing ? String(editing.customerId) : "",
    warehouseId: editing ? String(editing.warehouseId) : "",
    currency: editing?.currency ?? "EUR",
    notes: editing?.notes ?? "",
  });
  const [lines, setLines] = useState<LineDraft[]>(
    editing
      ? editing.lines.map((line) => ({
          productId: String(line.productId),
          quantity: String(line.quantity),
          unitPrice: String(line.unitPrice),
        }))
      : [EMPTY_LINE],
  );
  const action = useAction();
  const { values } = form;

  function changeLine(index: number, field: keyof LineDraft, value: string) {
    setLines((current) => current.map((line, position) => (position === index ? { ...line, [field]: value } : line)));
  }

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const body = {
      customerId: Number(values.customerId),
      warehouseId: Number(values.warehouseId),
      currency: values.currency.trim() || undefined,
      notes: values.notes.trim() || undefined,
      lines: lines.map((line) => ({
        productId: Number(line.productId),
        quantity: toNumber(line.quantity),
        unitPrice: toNumber(line.unitPrice),
      })),
    };
    const ok = await action.run(
      () => (editing ? put(`/core/customer-orders/${editing.id}`, body) : post("/core/customer-orders", body)),
      editing ? `Commande ${editing.number} modifiée` : "Commande créée en brouillon",
    );
    if (ok) {
      if (editing) {
        onCancelEdit();
      } else {
        form.set({ ...values, notes: "" });
        setLines([EMPTY_LINE]);
      }
      onDone();
    }
  }

  return (
    <Can role="SALES">
      <Card title={editing ? `Modifier la commande ${editing.number}` : "Nouvelle commande client"}>
        <form onSubmit={submit}>
          <div className="form-grid">
            <Field label="Client">
              <select {...form.bind("customerId")} required>
                <option value="">Choisir…</option>
                {customers
                  .filter((customer) => customer.active)
                  .map((customer) => (
                    <option key={customer.id} value={customer.id}>
                      {customer.code} — {customer.name}
                    </option>
                  ))}
              </select>
            </Field>
            <Field label="Entrepôt de livraison">
              <select {...form.bind("warehouseId")} required>
                <option value="">Choisir…</option>
                {warehouses
                  .filter((warehouse) => warehouse.active)
                  .map((warehouse) => (
                    <option key={warehouse.id} value={warehouse.id}>
                      {warehouse.code} — {warehouse.name}
                    </option>
                  ))}
              </select>
            </Field>
            <Field label="Devise">
              <input {...form.bind("currency")} maxLength={3} pattern="[A-Za-z]{3}" required />
            </Field>
            <Field label="Notes">
              <input {...form.bind("notes")} maxLength={500} />
            </Field>
          </div>
          <DataTable>
            <thead>
              <tr>
                <th>Produit</th>
                <th className="num">Quantité</th>
                <th className="num">Prix unitaire ({values.currency || "—"})</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {lines.map((line, index) => (
                <tr key={index}>
                  <td>
                    <select
                      value={line.productId}
                      onChange={(event) => changeLine(index, "productId", event.target.value)}
                    >
                      <option value="">Choisir…</option>
                      {products
                        .filter((product) => product.active)
                        .map((product) => (
                          <option key={product.id} value={product.id}>
                            {product.reference} — {product.name} ({product.unit})
                          </option>
                        ))}
                    </select>
                  </td>
                  <td className="num">
                    <input
                      value={line.quantity}
                      inputMode="decimal"
                      onChange={(event) => changeLine(index, "quantity", event.target.value)}
                    />
                  </td>
                  <td className="num">
                    <input
                      value={line.unitPrice}
                      inputMode="decimal"
                      onChange={(event) => changeLine(index, "unitPrice", event.target.value)}
                    />
                  </td>
                  <td>
                    <button
                      type="button"
                      className="secondary"
                      disabled={lines.length === 1}
                      onClick={() => setLines((current) => current.filter((_, position) => position !== index))}
                    >
                      Retirer
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </DataTable>
          <div className="toolbar">
            <button type="button" className="secondary" onClick={() => setLines((current) => [...current, EMPTY_LINE])}>
              Ajouter une ligne
            </button>
            <strong>
              Total :{" "}
              {formatMoney(
                draftTotal(lines),
                /^[A-Za-z]{3}$/.test(values.currency) ? values.currency.toUpperCase() : null,
              )}
            </strong>
            <button disabled={action.busy}>{editing ? "Enregistrer les modifications" : "Créer le brouillon"}</button>
            {editing && (
              <button type="button" className="secondary" onClick={onCancelEdit}>
                Annuler la modification
              </button>
            )}
          </div>
        </form>
        <ErrorBanner error={action.error} />
        <SuccessBanner message={action.done} />
      </Card>
    </Can>
  );
}

function OrdersTable({
  orders,
  invoiceNumbers,
  busy,
  onEdit,
  onTransition,
  onInvoice,
}: {
  orders: SalesOrder[];
  invoiceNumbers: Map<number, string>;
  busy: boolean;
  onEdit: (order: SalesOrder) => void;
  onTransition: (order: SalesOrder, transition: "confirm" | "deliver" | "cancel") => void;
  onInvoice: (order: SalesOrder) => void;
}) {
  return (
    <DataTable>
      <thead>
        <tr>
          <th>Numéro</th>
          <th>Client</th>
          <th>Lignes</th>
          <th className="num">Total</th>
          <th>Statut</th>
          <th>Créée le</th>
          <th>Actions</th>
        </tr>
      </thead>
      <tbody>
        {orders.map((order) => (
          <tr key={order.id}>
            <td>{order.number}</td>
            <td>{order.customerName}</td>
            <td className="muted">
              {order.lines.map((line) => `${line.productReference} × ${formatNumber(line.quantity)}`).join(" · ")}
            </td>
            <td className="num">{formatMoney(order.totalAmount, order.currency)}</td>
            <td>
              <StatusBadge status={order.status} />
            </td>
            <td className="muted">{formatDateTime(order.createdAt)}</td>
            <td>
              <div className="toolbar">
                {order.status === "DRAFT" && (
                  <>
                    <Can role="SALES">
                      <button className="secondary" disabled={busy} onClick={() => onEdit(order)}>
                        Modifier
                      </button>
                    </Can>
                    <Can role="SALES">
                      <button disabled={busy} onClick={() => onTransition(order, "confirm")}>
                        Confirmer
                      </button>
                    </Can>
                  </>
                )}
                {order.status === "CONFIRMED" && (
                  <Can role="SALES">
                    <button disabled={busy} onClick={() => onTransition(order, "deliver")}>
                      Livrer
                    </button>
                  </Can>
                )}
                {order.status === "DELIVERED" &&
                  (invoiceNumbers.has(order.id) ? (
                    <span className="muted">{invoiceNumbers.get(order.id)}</span>
                  ) : (
                    <Can role="SALES">
                      <button disabled={busy} onClick={() => onInvoice(order)}>
                        Facturer
                      </button>
                    </Can>
                  ))}
                {(order.status === "DRAFT" || order.status === "CONFIRMED") && (
                  <Can role="SALES">
                    <button className="secondary" disabled={busy} onClick={() => onTransition(order, "cancel")}>
                      Annuler
                    </button>
                  </Can>
                )}
              </div>
            </td>
          </tr>
        ))}
        {orders.length === 0 && (
          <tr>
            <td colSpan={7} className="muted">
              Aucune commande.
            </td>
          </tr>
        )}
      </tbody>
    </DataTable>
  );
}

function CustomerCard({ customers, onDone }: { customers: Customer[]; onDone: () => void }) {
  const form = useFields({ code: "", name: "", email: "", phone: "" });
  const action = useAction();

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const { email, phone, ...required } = form.values;
    const ok = await action.run(
      () => post("/core/customers", { ...required, email: email || undefined, phone: phone || undefined }),
      "Client créé",
    );
    if (ok) {
      form.reset();
      onDone();
    }
  }

  async function deactivate(customer: Customer) {
    if (window.confirm(`Désactiver le client ${customer.code} ?`)) {
      if (
        await action.run(() => patch(`/core/customers/${customer.id}/deactivate`), `Client ${customer.code} désactivé`)
      ) {
        onDone();
      }
    }
  }

  return (
    <Card title="Clients">
      <DataTable>
        <thead>
          <tr>
            <th>Code</th>
            <th>Nom</th>
            <th>E-mail</th>
            <th>Téléphone</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {customers
            .filter((customer) => customer.active)
            .map((customer) => (
              <tr key={customer.id}>
                <td>{customer.code}</td>
                <td>{customer.name}</td>
                <td className="muted">{customer.email ?? ""}</td>
                <td className="muted">{customer.phone ?? ""}</td>
                <td>
                  <Can role="SALES">
                    <button className="secondary" disabled={action.busy} onClick={() => void deactivate(customer)}>
                      Désactiver
                    </button>
                  </Can>
                </td>
              </tr>
            ))}
          {customers.every((customer) => !customer.active) && (
            <tr>
              <td colSpan={5} className="muted">
                Aucun client : créez-en un pour saisir une commande.
              </td>
            </tr>
          )}
        </tbody>
      </DataTable>
      <Can role="SALES">
        <form onSubmit={submit} className="form-grid">
          <h3>Nouveau client</h3>
          <Field label="Code">
            <input {...form.bind("code")} required maxLength={30} />
          </Field>
          <Field label="Nom">
            <input {...form.bind("name")} required maxLength={150} />
          </Field>
          <Field label="E-mail">
            <input {...form.bind("email")} type="email" maxLength={150} />
          </Field>
          <Field label="Téléphone">
            <input {...form.bind("phone")} maxLength={40} />
          </Field>
          <div className="form-actions">
            <button className="secondary" disabled={action.busy}>
              Créer
            </button>
          </div>
        </form>
      </Can>
      <ErrorBanner error={action.error} />
      <SuccessBanner message={action.done} />
    </Card>
  );
}

export default function SalesPage() {
  const [statusFilter, setStatusFilter] = useState<SalesOrderStatus | "">("");
  const [editing, setEditing] = useState<SalesOrder | null>(null);
  const customers = useAsync(() => get<Customer[]>("/core/customers"), []);
  const warehouses = useAsync(() => get<Warehouse[]>("/core/warehouses"), []);
  const products = useAsync(() => get<Product[]>("/core/products"), []);
  const orders = useAsync(
    () => get<PageResponse<SalesOrder>>(`/core/customer-orders${queryString({ status: statusFilter, size: 20 })}`),
    [statusFilter],
  );
  const invoices = useAsync(() => get<PageResponse<Invoice>>(`/core/invoices${queryString({ size: 20 })}`), []);
  const transition = useAction();

  const invoiceNumbers = new Map<number, string>(
    (invoices.data?.content ?? [])
      .filter((invoice) => invoice.status !== "CANCELLED")
      .map((invoice) => [invoice.orderId, invoice.number]),
  );

  async function issueInvoice(order: SalesOrder) {
    if (
      await transition.run(() => post("/core/invoices", { orderId: order.id }), `Commande ${order.number} facturée`)
    ) {
      await invoices.reload();
    }
  }

  async function runTransition(order: SalesOrder, step: "confirm" | "deliver" | "cancel") {
    const confirmations = {
      confirm: null,
      deliver: `Livrer la commande ${order.number} ? Le stock de l'entrepôt ${order.warehouseCode} sera diminué.`,
      cancel: `Annuler la commande ${order.number} ?`,
    };
    const question = confirmations[step];
    if (question && !window.confirm(question)) {
      return;
    }
    const messages = {
      confirm: `Commande ${order.number} confirmée`,
      deliver: `Commande ${order.number} livrée : stock mis à jour`,
      cancel: `Commande ${order.number} annulée`,
    };
    if (await transition.run(() => patch(`/core/customer-orders/${order.id}/${step}`), messages[step])) {
      await orders.reload();
    }
  }

  const error = customers.error ?? warehouses.error ?? products.error ?? orders.error ?? invoices.error;

  return (
    <>
      <div className="page-header">
        <h1>Ventes</h1>
      </div>
      <ErrorBanner error={error} />
      <Loading loading={orders.loading && !orders.data} />
      <Card
        title="Commandes clients"
        actions={
          <select
            value={statusFilter}
            onChange={(event) => setStatusFilter(event.target.value as SalesOrderStatus | "")}
            aria-label="Filtrer par statut"
          >
            <option value="">Tous les statuts</option>
            {STATUS_FILTERS.map((status) => (
              <option key={status} value={status}>
                {status}
              </option>
            ))}
          </select>
        }
      >
        <OrdersTable
          orders={orders.data?.content ?? []}
          invoiceNumbers={invoiceNumbers}
          busy={transition.busy}
          onEdit={setEditing}
          onTransition={(order, step) => void runTransition(order, step)}
          onInvoice={(order) => void issueInvoice(order)}
        />
        <ErrorBanner error={transition.error} />
        <SuccessBanner message={transition.done} />
      </Card>
      <InvoicesCard invoices={invoices.data} onChanged={invoices.reload} />
      <OrderForm
        key={editing?.id ?? "new"}
        customers={customers.data ?? []}
        warehouses={warehouses.data ?? []}
        products={products.data ?? []}
        editing={editing}
        onDone={orders.reload}
        onCancelEdit={() => setEditing(null)}
      />
      <CustomerCard customers={customers.data ?? []} onDone={customers.reload} />
    </>
  );
}
