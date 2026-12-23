import Can from "../Can";
import { useState } from "react";
import { get, patch, post } from "../api";
import { formatNumber, queryString, toNumber } from "../format";
import { useAction, useAsync, useFields } from "../hooks";
import type { Placement, Product, StorageLocation, Warehouse } from "../types";
import { Badge, Card, ErrorBanner, Field, Missing, SuccessBanner, DataTable } from "../ui";

const UNASSIGNED_LABEL = "Non affecté (zone de réception)";

function LocationForm({ warehouseId, onDone }: { warehouseId: string; onDone: () => void }) {
  const form = useFields({ code: "", name: "", description: "" });
  const action = useAction();

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const { code, name, description } = form.values;
    const body = { code, name, description: description || undefined };
    if (await action.run(() => post(`/core/warehouses/${warehouseId}/locations`, body), "Emplacement créé")) {
      form.reset();
      onDone();
    }
  }

  return (
    <Can role="STOCK">
      <form onSubmit={submit} className="form-grid">
        <h3>Nouvel emplacement</h3>
        <Field label="Code (ex. A-01-2)">
          <input {...form.bind("code")} required maxLength={30} />
        </Field>
        <Field label="Nom">
          <input {...form.bind("name")} required maxLength={100} />
        </Field>
        <Field label="Description">
          <input {...form.bind("description")} maxLength={255} />
        </Field>
        <div className="form-actions">
          <button className="secondary" disabled={action.busy}>
            Créer
          </button>
        </div>
        <ErrorBanner error={action.error} />
        <SuccessBanner message={action.done} />
      </form>
    </Can>
  );
}

function MoveForm({
  warehouseId,
  locations,
  placements,
  onDone,
}: {
  warehouseId: string;
  locations: StorageLocation[];
  placements: Placement[];
  onDone: () => void;
}) {
  const form = useFields({ productId: "", from: "", to: "", quantity: "", reason: "" });
  const action = useAction();
  const usable = locations.filter((location) => location.active);

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const { productId, from, to, quantity, reason } = form.values;
    const body = {
      productId: Number(productId),
      warehouseId: Number(warehouseId),
      fromLocationId: from ? Number(from) : undefined,
      toLocationId: to ? Number(to) : undefined,
      quantity: toNumber(quantity),
      reason: reason || undefined,
    };
    if (await action.run(() => post("/core/stock/placements/moves", body), "Déplacement enregistré")) {
      form.set({ ...form.values, quantity: "", reason: "" });
      onDone();
    }
  }

  return (
    <Can role="STOCK">
      <form onSubmit={submit} className="form-grid">
        <h3>Ranger ou déplacer du stock</h3>
        <Field label="Produit en stock">
          <select {...form.bind("productId")} required>
            <option value="">Choisir…</option>
            {placements.map((placement) => (
              <option key={placement.productId} value={placement.productId}>
                {placement.productReference} — {placement.productName}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Depuis">
          <select {...form.bind("from")}>
            <option value="">{UNASSIGNED_LABEL}</option>
            {locations.map((location) => (
              <option key={location.id} value={location.id}>
                {location.code} — {location.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Vers">
          <select {...form.bind("to")}>
            <option value="">{UNASSIGNED_LABEL}</option>
            {usable.map((location) => (
              <option key={location.id} value={location.id}>
                {location.code} — {location.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Quantité">
          <input {...form.bind("quantity")} inputMode="decimal" required />
        </Field>
        <Field label="Motif">
          <input {...form.bind("reason")} maxLength={255} />
        </Field>
        <div className="form-actions">
          <button disabled={action.busy}>Déplacer</button>
        </div>
        <ErrorBanner error={action.error} />
        <SuccessBanner message={action.done} />
      </form>
    </Can>
  );
}

export default function LocationsCard({
  products,
  warehouses,
  onChanged,
}: {
  products: Product[];
  warehouses: Warehouse[];
  onChanged: () => void;
}) {
  const [warehouseId, setWarehouseId] = useState("");
  const locations = useAsync(
    () =>
      warehouseId
        ? get<StorageLocation[]>(`/core/warehouses/${warehouseId}/locations`)
        : Promise.resolve([] as StorageLocation[]),
    [warehouseId],
  );
  const placements = useAsync(
    () =>
      warehouseId
        ? get<Placement[]>(`/core/stock/placements${queryString({ warehouseId })}`)
        : Promise.resolve([] as Placement[]),
    [warehouseId],
  );
  const action = useAction();
  const productsById = new Map(products.map((product) => [product.id, product]));

  async function reload() {
    await Promise.all([locations.reload(), placements.reload()]);
    onChanged();
  }

  async function deactivate(location: StorageLocation) {
    if (!window.confirm(`Désactiver l'emplacement ${location.code} ?`)) {
      return;
    }
    if (
      await action.run(
        () => patch(`/core/locations/${location.id}/deactivate`),
        `Emplacement ${location.code} désactivé`,
      )
    ) {
      await reload();
    }
  }

  return (
    <Card title="Emplacements de stockage">
      <Field label="Entrepôt">
        <select value={warehouseId} onChange={(event) => setWarehouseId(event.target.value)}>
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
      <ErrorBanner error={locations.error ?? placements.error ?? action.error} />
      <SuccessBanner message={action.done} />
      {!warehouseId && <p className="muted">Choisissez un entrepôt pour gérer ses emplacements et ranger son stock.</p>}
      {warehouseId && (
        <>
          <DataTable>
            <thead>
              <tr>
                <th>Code</th>
                <th>Nom</th>
                <th>Description</th>
                <th>État</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {locations.data?.map((location) => (
                <tr key={location.id}>
                  <td>{location.code}</td>
                  <td>{location.name}</td>
                  <td className="muted">{location.description ?? ""}</td>
                  <td>{location.active ? <Badge tone="ok">Actif</Badge> : <Badge>Désactivé</Badge>}</td>
                  <td>
                    {location.active && (
                      <Can role="STOCK">
                        <button className="secondary" disabled={action.busy} onClick={() => void deactivate(location)}>
                          Désactiver
                        </button>
                      </Can>
                    )}
                  </td>
                </tr>
              ))}
              {(locations.data?.length ?? 0) === 0 && (
                <tr>
                  <td colSpan={5} className="muted">
                    Aucun emplacement : tout le stock de cet entrepôt est « non affecté ».
                  </td>
                </tr>
              )}
            </tbody>
          </DataTable>
          <h3>Répartition du stock de l'entrepôt</h3>
          <DataTable>
            <thead>
              <tr>
                <th>Produit</th>
                <th className="num">Stock total</th>
                <th className="num">Non affecté</th>
                <th>Par emplacement</th>
              </tr>
            </thead>
            <tbody>
              {placements.data?.map((placement) => (
                <tr key={placement.productId}>
                  <td>
                    {placement.productReference} —{" "}
                    {productsById.get(placement.productId)?.name ?? placement.productName}
                  </td>
                  <td className="num">
                    {formatNumber(placement.total)} {placement.unit}
                  </td>
                  <td className="num">{formatNumber(placement.unassigned)}</td>
                  <td className="muted">
                    {placement.locations.length === 0 ? (
                      <Missing note="Ce stock n'est rangé dans aucun emplacement" />
                    ) : (
                      placement.locations
                        .map((item) => `${item.locationCode} : ${formatNumber(item.quantity)}`)
                        .join(" · ")
                    )}
                  </td>
                </tr>
              ))}
              {(placements.data?.length ?? 0) === 0 && (
                <tr>
                  <td colSpan={4} className="muted">
                    Aucun stock dans cet entrepôt.
                  </td>
                </tr>
              )}
            </tbody>
          </DataTable>
          <div className="form-columns">
            <LocationForm warehouseId={warehouseId} onDone={() => void reload()} />
            <MoveForm
              warehouseId={warehouseId}
              locations={locations.data ?? []}
              placements={placements.data ?? []}
              onDone={() => void reload()}
            />
          </div>
        </>
      )}
    </Card>
  );
}
