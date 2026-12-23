import Can from "../Can";
import { useMemo } from "react";
import { get, post } from "../api";
import { formatDateTime, formatNumber, formatQuantity, queryString, statusLabel, toNumber } from "../format";
import { useAction, useAsync, useFields } from "../hooks";
import type { Category, PageResponse, Product, StockLevel, StockMovement, StorageLocation, Warehouse } from "../types";
import { Badge, Card, ErrorBanner, Field, Loading, SuccessBanner, DataTable } from "../ui";
import LocationsCard from "./LocationsCard";

function MovementForm({ products, warehouses, onDone }: { products: Product[]; warehouses: Warehouse[]; onDone: () => void }) {
  const form = useFields({
    type: "entries",
    productId: "",
    warehouseId: "",
    destinationId: "",
    locationId: "",
    quantity: "",
    reason: "",
  });
  const action = useAction();
  const { values } = form;
  const locations = useAsync(
    () =>
      values.warehouseId
        ? get<StorageLocation[]>(`/core/warehouses/${values.warehouseId}/locations`)
        : Promise.resolve([] as StorageLocation[]),
    [values.warehouseId],
  );

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const quantity = toNumber(values.quantity);
    const body =
      values.type === "transfers"
        ? {
            productId: Number(values.productId),
            sourceWarehouseId: Number(values.warehouseId),
            destinationWarehouseId: Number(values.destinationId),
            quantity,
            reason: values.reason || undefined,
          }
        : {
            productId: Number(values.productId),
            warehouseId: Number(values.warehouseId),
            locationId: values.locationId ? Number(values.locationId) : undefined,
            quantity,
            reason: values.reason || undefined,
          };
    const ok = await action.run(() => post(`/core/stock/${values.type}`, body), "Mouvement enregistré");
    if (ok) {
      form.set({ ...values, quantity: "", reason: "" });
      onDone();
    }
  }

  return (
    <Can role="STOCK">
      <Card title="Mouvement de stock">
        <form onSubmit={submit} className="form-grid">
          <Field label="Type">
            <select {...form.bind("type")}>
              <option value="entries">Entrée</option>
              <option value="exits">Sortie</option>
              <option value="transfers">Transfert</option>
            </select>
          </Field>
          <Field label="Produit">
            <select {...form.bind("productId")} required>
              <option value="">Choisir…</option>
              {products.filter((p) => p.active).map((product) => (
                <option key={product.id} value={product.id}>
                  {product.reference} — {product.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label={values.type === "transfers" ? "Entrepôt source" : "Entrepôt"}>
            <select {...form.bind("warehouseId")} required>
              <option value="">Choisir…</option>
              {warehouses.filter((w) => w.active).map((warehouse) => (
                <option key={warehouse.id} value={warehouse.id}>
                  {warehouse.code} — {warehouse.name}
                </option>
              ))}
            </select>
          </Field>
          {values.type !== "transfers" && (
            <Field label="Emplacement (facultatif)">
              <select {...form.bind("locationId")}>
                <option value="">{values.type === "entries" ? "Non affecté (zone de réception)" : "Automatique (non affecté d'abord)"}</option>
                {locations.data?.filter((location) => location.active).map((location) => (
                  <option key={location.id} value={location.id}>
                    {location.code} — {location.name}
                  </option>
                ))}
              </select>
            </Field>
          )}
          {values.type === "transfers" && (
            <Field label="Entrepôt destination">
              <select {...form.bind("destinationId")} required>
                <option value="">Choisir…</option>
                {warehouses.filter((w) => w.active && String(w.id) !== values.warehouseId).map((warehouse) => (
                  <option key={warehouse.id} value={warehouse.id}>
                    {warehouse.code} — {warehouse.name}
                  </option>
                ))}
              </select>
            </Field>
          )}
          <Field label="Quantité">
            <input {...form.bind("quantity")} inputMode="decimal" required />
          </Field>
          <Field label="Motif">
            <input {...form.bind("reason")} maxLength={255} />
          </Field>
          <div className="form-actions">
            <button disabled={action.busy}>Enregistrer</button>
          </div>
        </form>
        <ErrorBanner error={action.error} />
        <SuccessBanner message={action.done} />
      </Card>
    </Can>
  );
}

function ReferenceForms({ categories, onDone }: { categories: Category[]; onDone: () => void }) {
  const category = useFields({ name: "" });
  const warehouse = useFields({ code: "", name: "" });
  const product = useFields({ reference: "", name: "", categoryId: "", unit: "pcs", minimumThreshold: "0" });
  const action = useAction();

  async function create(path: string, body: unknown, message: string, reset: () => void) {
    if (await action.run(() => post(path, body), message)) {
      reset();
      onDone();
    }
  }

  return (
    <Can role="STOCK">
      <Card title="Référentiel (catégories, entrepôts, produits)">
        <div className="subsections">
          <section className="subsection">
            <h3>Catégories</h3>
          <form
            className="form-grid"
            onSubmit={(event) => {
              event.preventDefault();
              void create("/core/categories", category.values, "Catégorie créée", category.reset);
            }}
          >
            <h4>Nouvelle catégorie</h4>
            <Field label="Nom">
              <input {...category.bind("name")} required maxLength={100} />
            </Field>
            <div className="form-actions">
              <button className="secondary" disabled={action.busy}>Créer</button>
            </div>
          </form>
          </section>
          <section className="subsection">
            <h3>Entrepôts</h3>
          <form
            className="form-grid"
            onSubmit={(event) => {
              event.preventDefault();
              void create("/core/warehouses", warehouse.values, "Entrepôt créé", warehouse.reset);
            }}
          >
            <h4>Nouvel entrepôt</h4>
            <Field label="Code">
              <input {...warehouse.bind("code")} required maxLength={30} />
            </Field>
            <Field label="Nom">
              <input {...warehouse.bind("name")} required maxLength={100} />
            </Field>
            <div className="form-actions">
              <button className="secondary" disabled={action.busy}>Créer</button>
            </div>
          </form>
          </section>
          <section className="subsection subsection-wide">
            <h3>Produits</h3>
          <form
            className="form-grid"
            onSubmit={(event) => {
              event.preventDefault();
              const { categoryId, minimumThreshold, ...rest } = product.values;
              void create(
                "/core/products",
                { ...rest, categoryId: Number(categoryId), minimumThreshold: toNumber(minimumThreshold) },
                "Produit créé",
                product.reset,
              );
            }}
          >
            <h4>Nouveau produit</h4>
            <Field label="Référence">
              <input {...product.bind("reference")} required maxLength={50} />
            </Field>
            <Field label="Nom">
              <input {...product.bind("name")} required maxLength={150} />
            </Field>
            <Field label="Catégorie">
              <select {...product.bind("categoryId")} required>
                <option value="">Choisir…</option>
                {categories.filter((c) => c.active).map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </Field>
            <Field label="Unité">
              <input {...product.bind("unit")} required maxLength={20} />
            </Field>
            <Field label="Seuil minimal">
              <input {...product.bind("minimumThreshold")} inputMode="decimal" required />
            </Field>
            <div className="form-actions">
              <button className="secondary" disabled={action.busy}>Créer</button>
            </div>
          </form>
          </section>
        </div>
        <ErrorBanner error={action.error} />
        <SuccessBanner message={action.done} />
      </Card>
    </Can>
  );
}

export default function StockPage() {
  const products = useAsync(() => get<Product[]>("/core/products"), []);
  const warehouses = useAsync(() => get<Warehouse[]>("/core/warehouses"), []);
  const categories = useAsync(() => get<Category[]>("/core/categories"), []);
  const levels = useAsync(() => get<StockLevel[]>("/core/stock/levels"), []);
  const movements = useAsync(
    () => get<PageResponse<StockMovement>>(`/core/stock/movements${queryString({ size: 100 })}`),
    [],
  );

  const totals = useMemo(() => {
    const byProduct = new Map<number, number>();
    levels.data?.forEach((level) => byProduct.set(level.productId, (byProduct.get(level.productId) ?? 0) + level.quantity));
    return byProduct;
  }, [levels.data]);

  async function reloadAll() {
    await Promise.all([products.reload(), warehouses.reload(), categories.reload(), levels.reload(), movements.reload()]);
  }

  const error = products.error ?? warehouses.error ?? levels.error ?? movements.error ?? categories.error;
  const activeProducts = products.data?.filter((product) => product.active) ?? [];

  return (
    <>
      <div className="page-header">
        <h1>Stock</h1>
      </div>
      <ErrorBanner error={error} />
      <Loading loading={products.loading && !products.data} />
      <Card title="Niveaux de stock">
        <DataTable>
          <thead>
            <tr>
              <th>Référence</th>
              <th>Produit</th>
              <th className="num">Stock total</th>
              <th className="num">Seuil minimal</th>
              <th>Entrepôts</th>
              <th>État</th>
            </tr>
          </thead>
          <tbody>
            {activeProducts.map((product) => {
              const total = totals.get(product.id) ?? 0;
              const below = product.minimumThreshold > 0 && total < product.minimumThreshold;
              const details = levels.data?.filter((level) => level.productId === product.id && level.quantity > 0) ?? [];
              return (
                <tr key={product.id}>
                  <td>{product.reference}</td>
                  <td>{product.name}</td>
                  <td className="num">{formatQuantity(total, product.unit)}</td>
                  <td className="num">{formatQuantity(product.minimumThreshold, product.unit)}</td>
                  <td className="muted">
                    {details.map((level) => `${level.warehouseCode} : ${formatNumber(level.quantity)}`).join(" · ")}
                  </td>
                  <td>{below ? <Badge tone="danger">Sous le seuil</Badge> : <Badge tone="ok">Suffisant</Badge>}</td>
                </tr>
              );
            })}
            {activeProducts.length === 0 && !products.loading && (
              <tr>
                <td colSpan={6} className="muted">
                  Aucun produit : créez d'abord une catégorie, un entrepôt puis un produit (section Référentiel).
                </td>
              </tr>
            )}
          </tbody>
        </DataTable>
      </Card>
      <MovementForm products={products.data ?? []} warehouses={warehouses.data ?? []} onDone={reloadAll} />
      <LocationsCard products={products.data ?? []} warehouses={warehouses.data ?? []} onChanged={reloadAll} />
      <Card title="Derniers mouvements">
        <DataTable>
          <thead>
            <tr>
              <th>Date</th>
              <th>Produit</th>
              <th>Entrepôt</th>
              <th>Type</th>
              <th className="num">Quantité</th>
              <th className="num">Solde</th>
              <th>Origine</th>
            </tr>
          </thead>
          <tbody>
            {movements.data?.content.map((movement) => (
              <tr key={movement.id}>
                <td>{formatDateTime(movement.createdAt)}</td>
                <td>{movement.productReference}</td>
                <td>{movement.warehouseCode}</td>
                <td>{statusLabel(movement.type)}</td>
                <td className="num">{formatNumber(movement.quantity)}</td>
                <td className="num">{formatNumber(movement.balanceAfter)}</td>
                <td className="muted">{movement.performedBy}</td>
              </tr>
            ))}
          </tbody>
        </DataTable>
      </Card>
      <ReferenceForms categories={categories.data ?? []} onDone={reloadAll} />
    </>
  );
}
