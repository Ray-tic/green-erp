import { useState } from "react";
import { get } from "../api";
import { formatDateTime, formatNumber, qualityLabel } from "../format";
import { useAsync } from "../hooks";
import type { Product, Provenance } from "../types";
import { Badge, Card, ErrorBanner, Field, Loading, Missing, DataTable } from "../ui";

export default function ProvenanceCard() {
  const [productId, setProductId] = useState("");
  const products = useAsync(() => get<Product[]>("/core/products"), []);
  const provenance = useAsync(
    () => (productId ? get<Provenance>(`/procurement/products/${productId}/provenance`) : Promise.resolve(null)),
    [productId],
  );
  const data = provenance.data;

  return (
    <Card title="Provenance des produits">
      <Field label="Produit">
        <select value={productId} onChange={(event) => setProductId(event.target.value)}>
          <option value="">Choisir…</option>
          {products.data?.map((product) => (
            <option key={product.id} value={product.id}>
              {product.reference} — {product.name}
            </option>
          ))}
        </select>
      </Field>
      <ErrorBanner error={products.error ?? provenance.error} />
      <Loading loading={provenance.loading && !data} />
      {productId && data && data.lines.length === 0 && (
        <p className="muted">Aucune quantité reçue pour ce produit : sa provenance n'est pas encore connue.</p>
      )}
      {data && data.lines.length > 0 && (
        <>
          <h3>
            Pays d'origine ({formatNumber(data.totalReceived)} {data.unit} reçus)
          </h3>
          <DataTable>
            <thead>
              <tr>
                <th>Pays</th>
                <th className="num">Quantité reçue</th>
                <th className="num">Part</th>
              </tr>
            </thead>
            <tbody>
              {data.byOrigin.map((origin) => (
                <tr key={origin.originCountry}>
                  <td>{origin.originCountry}</td>
                  <td className="num">
                    {formatNumber(origin.quantity)} {data.unit}
                  </td>
                  <td className="num">{formatNumber(origin.sharePercent)} %</td>
                </tr>
              ))}
            </tbody>
          </DataTable>
          <h3>Détail par commande</h3>
          <DataTable>
            <thead>
              <tr>
                <th>Commande</th>
                <th>Fournisseur</th>
                <th>Origine · transport</th>
                <th className="num">Reçu</th>
                <th>CO₂e par unité</th>
                <th>Lots</th>
                <th>Dernière réception</th>
              </tr>
            </thead>
            <tbody>
              {data.lines.map((line) => (
                <tr key={line.purchaseOrderId}>
                  <td>{line.purchaseOrderId}</td>
                  <td>{line.supplierName}</td>
                  <td>
                    {line.originCountry} · {line.transportMode}
                  </td>
                  <td className="num">
                    {formatNumber(line.receivedQuantity)} {line.unit}
                  </td>
                  <td>
                    {line.co2ePerUnitKg === null ? (
                      <Missing note="Aucune donnée environnementale dans l'offre retenue" />
                    ) : (
                      <>
                        {formatNumber(line.co2ePerUnitKg)} kg <Badge>{qualityLabel(line.dataQuality)}</Badge>
                      </>
                    )}
                  </td>
                  <td className="muted">
                    {line.lotReferences.length > 0 ? line.lotReferences.join(", ") : "Aucun lot saisi"}
                  </td>
                  <td className="muted">{line.lastReceivedAt ? formatDateTime(line.lastReceivedAt) : ""}</td>
                </tr>
              ))}
            </tbody>
          </DataTable>
        </>
      )}
    </Card>
  );
}
