import Can from "../Can";
import { useState } from "react";
import { get, patch, post } from "../api";
import { formatDate, formatNumber, monthStartIso, qualityLabel, queryString, statusLabel, todayIso, toNumber } from "../format";
import { useAction, useAsync, useFields } from "../hooks";
import type { Alert, EmissionFactor, EnvironmentSummary, PurchaseEmission, ResourceType, Threshold } from "../types";
import { Badge, Card, ErrorBanner, Field, Loading, Missing, StatusBadge, SuccessBanner, DataTable } from "../ui";

function SummaryCard({ summary, from, to }: { summary: EnvironmentSummary; from: string; to: string }) {
  const total = summary.total;
  return (
    <Card title={`Synthèse du ${formatDate(from)} au ${formatDate(to)}`}>
      <div className="metrics">
        {Object.entries(total.consumptionByResource).map(([code, quantity]) => (
          <div className="metric" key={code}>
            <span className="metric-label">Consommation {code}</span>
            <span className="metric-value">
              {formatNumber(quantity)} {summary.consumptionUnits[code] ?? ""}
            </span>
          </div>
        ))}
        <div className="metric">
          <span className="metric-label">Déchets produits</span>
          <span className="metric-value">{formatNumber(total.wasteKg)} kg</span>
        </div>
        <div className="metric">
          <span className="metric-label">Recyclés ou valorisés</span>
          <span className="metric-value">{formatNumber(total.recycledKg)} kg</span>
        </div>
        <div className="metric">
          <span className="metric-label">Taux de recyclage</span>
          <span className="metric-value">
            {total.recyclingRatePercent === null ? <Missing note="Aucun déchet sur la période" /> : `${formatNumber(total.recyclingRatePercent)} %`}
          </span>
        </div>
        <div className="metric">
          <span className="metric-label">Émissions de l'activité</span>
          <span className="metric-value">
            {total.emissionsKgCo2e === null ? (
              <Missing note="Aucun calcul d'émissions sur la période" />
            ) : (
              <>
                {formatNumber(total.emissionsKgCo2e)} kgCO₂e {summary.emissionsAreEstimates && <Badge tone="warn">Estimation</Badge>}
              </>
            )}
          </span>
        </div>
        <div className="metric">
          <span className="metric-label">Émissions des achats</span>
          <span className="metric-value">
            {total.purchaseEmissionsKgCo2e === null ? (
              <Missing note="Aucune réception avec donnée CO₂e du fournisseur" />
            ) : (
              `${formatNumber(total.purchaseEmissionsKgCo2e)} kgCO₂e`
            )}
          </span>
        </div>
      </div>
      {summary.warnings.map((warning) => (
        <p className="warning" key={warning}>
          {warning}
        </p>
      ))}
    </Card>
  );
}

function ConsumptionForm({ resourceTypes, onDone }: { resourceTypes: ResourceType[]; onDone: () => void }) {
  const form = useFields({
    resourceTypeCode: "ELECTRICITY",
    quantity: "",
    periodStart: monthStartIso(),
    periodEnd: todayIso(),
    site: "",
    activity: "",
    dataQuality: "DECLARED",
    source: "",
  });
  const action = useAction();

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const body = { ...form.values, quantity: toNumber(form.values.quantity) };
    if (await action.run(() => post("/sustainability/consumptions", body), "Consommation enregistrée")) {
      form.set({ ...form.values, quantity: "" });
      onDone();
    }
  }

  return (
    <Can role="ENVIRONMENT">
      <Card title="Saisir une consommation">
        <form onSubmit={submit} className="form-grid">
          <Field label="Ressource">
            <select {...form.bind("resourceTypeCode")}>
              {resourceTypes.filter((type) => type.active).map((type) => (
                <option key={type.code} value={type.code}>
                  {type.name} ({type.unit})
                </option>
              ))}
            </select>
          </Field>
          <Field label="Quantité">
            <input {...form.bind("quantity")} inputMode="decimal" required />
          </Field>
          <Field label="Début de période">
            <input type="date" {...form.bind("periodStart")} required />
          </Field>
          <Field label="Fin de période">
            <input type="date" {...form.bind("periodEnd")} required />
          </Field>
          <Field label="Site">
            <input {...form.bind("site")} maxLength={100} />
          </Field>
          <Field label="Activité">
            <input {...form.bind("activity")} maxLength={100} />
          </Field>
          <Field label="Fiabilité de la donnée">
            <select {...form.bind("dataQuality")}>
              <option value="DECLARED">Déclarée</option>
              <option value="ESTIMATED">Estimée</option>
              <option value="VERIFIED">Vérifiée (mesure)</option>
            </select>
          </Field>
          <Field label="Source (facture, compteur…)">
            <input {...form.bind("source")} maxLength={255} />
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

function WasteForm({ onDone }: { onDone: () => void }) {
  const form = useFields({
    kind: "waste",
    wasteType: "CARDBOARD",
    quantityKg: "",
    treatment: "RECYCLED",
    periodStart: monthStartIso(),
    periodEnd: todayIso(),
    site: "",
    activity: "",
    dataQuality: "DECLARED",
  });
  const action = useAction();
  const recycling = form.values.kind === "recycling";

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    const { kind, treatment, ...rest } = form.values;
    const body = { ...rest, quantityKg: toNumber(rest.quantityKg), ...(recycling ? { treatment } : {}) };
    const path = recycling ? "/sustainability/recycling-records" : "/sustainability/waste-records";
    if (await action.run(() => post(path, body), recycling ? "Recyclage enregistré" : "Déchet enregistré")) {
      form.set({ ...form.values, quantityKg: "" });
      onDone();
    }
  }

  return (
    <Can role="ENVIRONMENT">
      <Card title="Saisir des déchets ou du recyclage">
        <form onSubmit={submit} className="form-grid">
          <Field label="Nature">
            <select {...form.bind("kind")}>
              <option value="waste">Déchets produits</option>
              <option value="recycling">Déchets recyclés ou valorisés</option>
            </select>
          </Field>
          <Field label="Type de déchet (code)">
            <input {...form.bind("wasteType")} required maxLength={60} />
          </Field>
          <Field label="Quantité (kg)">
            <input {...form.bind("quantityKg")} inputMode="decimal" required />
          </Field>
          {recycling && (
            <Field label="Traitement">
              <select {...form.bind("treatment")}>
                <option value="RECYCLED">Recyclé</option>
                <option value="RECOVERED">Valorisé</option>
              </select>
            </Field>
          )}
          <Field label="Début de période">
            <input type="date" {...form.bind("periodStart")} required />
          </Field>
          <Field label="Fin de période">
            <input type="date" {...form.bind("periodEnd")} required />
          </Field>
          <Field label="Site">
            <input {...form.bind("site")} maxLength={100} />
          </Field>
          <Field label="Fiabilité de la donnée">
            <select {...form.bind("dataQuality")}>
              <option value="DECLARED">Déclarée</option>
              <option value="ESTIMATED">Estimée</option>
              <option value="VERIFIED">Vérifiée (mesure)</option>
            </select>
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

function AlertsCard({
  alerts,
  thresholds,
  onChanged,
}: {
  alerts: Alert[];
  thresholds: Threshold[];
  onChanged: () => void;
}) {
  const action = useAction();
  const form = useFields({ name: "", metric: "CONSUMPTION", subjectCode: "ELECTRICITY", limitValue: "" });

  async function acknowledge(alert: Alert) {
    if (await action.run(() => patch(`/sustainability/alerts/${alert.id}/acknowledge`), "Alerte acquittée")) {
      onChanged();
    }
  }

  async function createThreshold(event: React.FormEvent) {
    event.preventDefault();
    const { subjectCode, limitValue, ...rest } = form.values;
    const body = {
      ...rest,
      subjectCode: form.values.metric === "EMISSIONS" ? undefined : subjectCode || undefined,
      limitValue: toNumber(limitValue),
    };
    if (await action.run(() => post("/sustainability/thresholds", body), "Seuil créé")) {
      form.reset();
      onChanged();
    }
  }

  return (
    <Card title="Seuils et alertes">
      <DataTable>
        <thead>
          <tr>
            <th>Mois</th>
            <th>Seuil</th>
            <th className="num">Observé</th>
            <th className="num">Limite</th>
            <th>Statut</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {alerts.map((alert) => (
            <tr key={alert.id}>
              <td>{alert.periodMonth.slice(0, 7)}</td>
              <td>{alert.thresholdName}</td>
              <td className="num">
                {formatNumber(alert.observedValue)} {alert.unit}
              </td>
              <td className="num">
                {formatNumber(alert.limitValue)} {alert.unit}
              </td>
              <td>
                <StatusBadge status={alert.status} />
              </td>
              <td>
                {alert.status === "OPEN" && <Can role="ENVIRONMENT"><button onClick={() => void acknowledge(alert)}>Acquitter</button></Can>}
              </td>
            </tr>
          ))}
          {alerts.length === 0 && (
            <tr>
              <td colSpan={6} className="muted">
                Aucune alerte.
              </td>
            </tr>
          )}
        </tbody>
      </DataTable>
      <h3>Seuils actifs ({thresholds.filter((threshold) => threshold.active).length})</h3>
      <ul className="plain">
        {thresholds.filter((threshold) => threshold.active).map((threshold) => (
          <li key={threshold.id}>
            {threshold.name} : {statusLabel(threshold.metric)} {threshold.subjectCode ?? ""} ≤ {formatNumber(threshold.limitValue)}{" "}
            {threshold.unit} par mois
          </li>
        ))}
      </ul>
      <Can role="ENVIRONMENT">
        <form onSubmit={createThreshold} className="form-inline">
          <Field label="Nom">
            <input {...form.bind("name")} required maxLength={150} />
          </Field>
          <Field label="Mesure">
            <select {...form.bind("metric")}>
              <option value="CONSUMPTION">Consommation</option>
              <option value="WASTE">Déchets</option>
              <option value="EMISSIONS">Émissions</option>
            </select>
          </Field>
          {form.values.metric !== "EMISSIONS" && (
            <Field label="Code (ressource ou type de déchet)">
              <input {...form.bind("subjectCode")} maxLength={60} />
            </Field>
          )}
          <Field label="Limite mensuelle">
            <input {...form.bind("limitValue")} inputMode="decimal" required size={8} />
          </Field>
          <button className="secondary" disabled={action.busy}>Créer le seuil</button>
        </form>
      </Can>
      <ErrorBanner error={action.error} />
      <SuccessBanner message={action.done} />
    </Card>
  );
}

function FactorsCard({ factors }: { factors: EmissionFactor[] }) {
  return (
    <Card title="Facteurs d'émission utilisés">
      <DataTable>
        <thead>
          <tr>
            <th>Activité</th>
            <th>Sujet</th>
            <th className="num">kgCO₂e par unité</th>
            <th>Unité</th>
            <th>Valide depuis</th>
            <th>Source</th>
          </tr>
        </thead>
        <tbody>
          {factors.map((factor) => (
            <tr key={factor.id}>
              <td>{factor.activityType === "RESOURCE" ? "Ressource" : "Déchet"}</td>
              <td>{factor.subjectCode}</td>
              <td className="num">{formatNumber(factor.valueKgCo2ePerUnit)}</td>
              <td>{factor.unit}</td>
              <td>{formatDate(factor.validFrom)}</td>
              <td>
                {factor.demoData && <Badge tone="warn">Valeur fictive</Badge>} <span className="muted">{factor.source}</span>
              </td>
            </tr>
          ))}
        </tbody>
      </DataTable>
    </Card>
  );
}

function PurchaseEmissionsCard({ emissions }: { emissions: PurchaseEmission[] }) {
  return (
    <Card title="Émissions des achats reçus">
      <DataTable>
        <thead>
          <tr>
            <th>Reçu le</th>
            <th>Commande</th>
            <th>Produit</th>
            <th>Fournisseur</th>
            <th className="num">Quantité</th>
            <th>CO₂e par unité</th>
            <th className="num">Émissions</th>
          </tr>
        </thead>
        <tbody>
          {emissions.map((emission) => (
            <tr key={emission.id}>
              <td>{formatDate(emission.receivedOn)}</td>
              <td>{emission.purchaseOrderId}</td>
              <td>{emission.productReference}</td>
              <td>{emission.supplierName}</td>
              <td className="num">
                {formatNumber(emission.quantity)} {emission.unit}
              </td>
              <td>
                {emission.co2ePerUnitKg === null ? (
                  <Missing note={emission.source} />
                ) : (
                  <>
                    {formatNumber(emission.co2ePerUnitKg)} kg <Badge>{qualityLabel(emission.dataQuality)}</Badge>
                  </>
                )}
              </td>
              <td className="num">
                {emission.resultKgCo2e === null ? (
                  <Badge tone="warn">Sans donnée fournisseur</Badge>
                ) : (
                  <>
                    {formatNumber(emission.resultKgCo2e)} kgCO₂e {emission.estimate && <Badge tone="warn">Estimation</Badge>}
                  </>
                )}
              </td>
            </tr>
          ))}
          {emissions.length === 0 && (
            <tr>
              <td colSpan={7} className="muted">
                Aucune réception d'achat enregistrée.
              </td>
            </tr>
          )}
        </tbody>
      </DataTable>
    </Card>
  );
}

export default function EnvironmentPage() {
  const [from, setFrom] = useState(monthStartIso());
  const [to, setTo] = useState(todayIso());
  const summary = useAsync(
    () => get<EnvironmentSummary>(`/sustainability/indicators/summary${queryString({ from, to })}`),
    [from, to],
  );
  const resourceTypes = useAsync(() => get<ResourceType[]>("/sustainability/resource-types"), []);
  const factors = useAsync(() => get<EmissionFactor[]>("/sustainability/emission-factors"), []);
  const alerts = useAsync(() => get<Alert[]>("/sustainability/alerts"), []);
  const thresholds = useAsync(() => get<Threshold[]>("/sustainability/thresholds"), []);
  const purchaseEmissions = useAsync(() => get<PurchaseEmission[]>("/sustainability/purchase-emissions"), []);

  function reloadData() {
    void summary.reload();
    void alerts.reload();
  }

  const error =
    summary.error ?? resourceTypes.error ?? factors.error ?? alerts.error ?? thresholds.error ?? purchaseEmissions.error;

  return (
    <>
      <div className="page-header">
        <h1>Environnement</h1>
        <form className="form-inline" onSubmit={(event) => event.preventDefault()}>
          <Field label="Du">
            <input type="date" value={from} max={to} onChange={(event) => setFrom(event.target.value)} />
          </Field>
          <Field label="Au">
            <input type="date" value={to} min={from} onChange={(event) => setTo(event.target.value)} />
          </Field>
        </form>
      </div>
      <ErrorBanner error={error} />
      <Loading loading={summary.loading && !summary.data} />
      {summary.data && <SummaryCard summary={summary.data} from={from} to={to} />}
      <ConsumptionForm resourceTypes={resourceTypes.data ?? []} onDone={reloadData} />
      <WasteForm onDone={reloadData} />
      <AlertsCard alerts={alerts.data ?? []} thresholds={thresholds.data ?? []} onChanged={() => { reloadData(); void thresholds.reload(); }} />
      <PurchaseEmissionsCard emissions={purchaseEmissions.data ?? []} />
      <FactorsCard factors={factors.data ?? []} />
    </>
  );
}
