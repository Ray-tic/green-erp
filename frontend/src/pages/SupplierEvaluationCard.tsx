import Can from "../Can";
import { get, post } from "../api";
import { formatNumber } from "../format";
import { useAction, useAsync, useFields } from "../hooks";
import type { PurchaseOrder, Supplier, SupplierEvaluation } from "../types";
import { Badge, Card, ErrorBanner, Field, Loading, Missing, SuccessBanner, DataTable } from "../ui";

function criterionCell(evaluation: SupplierEvaluation, code: string) {
  const criterion = evaluation.criteria.find((item) => item.code === code);
  if (!criterion) {
    return <span className="muted">Désactivé</span>;
  }
  return criterion.score === null ? (
    <Missing note={criterion.basis} />
  ) : (
    <span title={criterion.basis}>{formatNumber(criterion.score)}</span>
  );
}

function RatingForm({
  suppliers,
  orders,
  onDone,
}: {
  suppliers: Supplier[];
  orders: PurchaseOrder[];
  onDone: () => void;
}) {
  const form = useFields({ supplierId: "", purchaseOrderId: "", rating: "5", comment: "" });
  const action = useAction();
  const ratableOrders = orders.filter(
    (order) =>
      String(order.supplierId) === form.values.supplierId &&
      (order.status === "RECEIVED" || order.status === "PARTIALLY_RECEIVED"),
  );

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const { supplierId, purchaseOrderId, rating, comment } = form.values;
    const body = {
      purchaseOrderId: purchaseOrderId ? Number(purchaseOrderId) : undefined,
      rating: Number(rating),
      comment: comment || undefined,
    };
    if (await action.run(() => post(`/procurement/suppliers/${supplierId}/ratings`, body), "Note enregistrée")) {
      form.reset();
      onDone();
    }
  }

  return (
    <Can role="PURCHASING">
      <form onSubmit={submit} className="form-grid">
        <h3>Noter un fournisseur</h3>
        <Field label="Fournisseur">
          <select {...form.bind("supplierId")} required>
            <option value="">Choisir…</option>
            {suppliers.map((supplier) => (
              <option key={supplier.id} value={supplier.id}>
                {supplier.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Commande reçue (facultatif, une note par commande)">
          <select {...form.bind("purchaseOrderId")}>
            <option value="">Avis général</option>
            {ratableOrders.map((order) => (
              <option key={order.id} value={order.id}>
                N° {order.id} — {order.productReference}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Note (1 à 5)">
          <select {...form.bind("rating")}>
            {[5, 4, 3, 2, 1].map((value) => (
              <option key={value} value={value}>
                {value}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Commentaire">
          <input {...form.bind("comment")} maxLength={255} />
        </Field>
        <div className="form-actions">
          <button className="secondary" disabled={action.busy}>
            Enregistrer la note
          </button>
        </div>
        <ErrorBanner error={action.error} />
        <SuccessBanner message={action.done} />
      </form>
    </Can>
  );
}

export default function SupplierEvaluationCard({
  suppliers,
  orders,
}: {
  suppliers: Supplier[];
  orders: PurchaseOrder[];
}) {
  const evaluations = useAsync(() => get<SupplierEvaluation[]>("/procurement/suppliers/evaluations"), []);

  return (
    <Card title="Évaluation des fournisseurs">
      <ErrorBanner error={evaluations.error} />
      <Loading loading={evaluations.loading && !evaluations.data} />
      <DataTable>
        <thead>
          <tr>
            <th>Fournisseur</th>
            <th className="num">Score global</th>
            <th className="num">Ponctualité</th>
            <th className="num">Qualité</th>
            <th className="num">Fiabilité CO₂e</th>
            <th>Livraisons</th>
            <th>Avis</th>
          </tr>
        </thead>
        <tbody>
          {evaluations.data?.map((evaluation) => (
            <tr key={evaluation.supplierId}>
              <td>
                {evaluation.supplierName} {!evaluation.active && <Badge>Désactivé</Badge>}
              </td>
              <td className="num">
                {evaluation.overallScore === null ? (
                  <Missing note="Aucun critère n'a de données" />
                ) : (
                  <strong>{formatNumber(evaluation.overallScore)}</strong>
                )}
              </td>
              <td className="num">{criterionCell(evaluation, "PUNCTUALITY")}</td>
              <td className="num">{criterionCell(evaluation, "QUALITY")}</td>
              <td className="num">{criterionCell(evaluation, "ENVIRONMENTAL_DATA_RELIABILITY")}</td>
              <td className="muted">
                {evaluation.counts.ordersOnTime} à l'heure · {evaluation.counts.ordersLate} en retard
                {evaluation.counts.averageDelayDays !== null &&
                  ` (${formatNumber(evaluation.counts.averageDelayDays)} j en moyenne)`}
              </td>
              <td className="muted">
                {evaluation.counts.averageRating === null
                  ? "Aucune note"
                  : `${formatNumber(evaluation.counts.averageRating)} / 5 (${evaluation.counts.ratingsCount})`}
              </td>
            </tr>
          ))}
          {(evaluations.data?.length ?? 0) === 0 && (
            <tr>
              <td colSpan={7} className="muted">
                Aucun fournisseur.
              </td>
            </tr>
          )}
        </tbody>
      </DataTable>
      <p className="muted">
        Scores sur 100. Un critère sans donnée n'est pas compté comme zéro : il est ignoré et les poids des autres
        critères sont renormalisés. La fiabilité CO₂e mesure la qualité des données fournies (vérifiée, estimée,
        déclarée), pas le niveau d'émissions. Les poids se règlent dans la configuration du service.
      </p>
      <RatingForm suppliers={suppliers} orders={orders} onDone={evaluations.reload} />
    </Card>
  );
}
