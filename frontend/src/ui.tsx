import { useLayoutEffect, useRef, type ReactNode } from "react";
import { ApiError } from "./api";
import { statusLabel } from "./format";

export function Card({ title, actions, children }: { title: string; actions?: ReactNode; children: ReactNode }) {
  return (
    <section className="card">
      <header className="card-header">
        <h2>{title}</h2>
        {actions && <div className="card-actions">{actions}</div>}
      </header>
      {children}
    </section>
  );
}

export function Badge({ tone = "neutral", children }: { tone?: "ok" | "warn" | "danger" | "neutral"; children: ReactNode }) {
  return <span className={`badge badge-${tone}`}>{children}</span>;
}

const statusTones: Record<string, "ok" | "warn" | "danger" | "neutral"> = {
  AVAILABLE: "ok",
  UNAVAILABLE: "danger",
  VALIDATED: "ok",
  RECEIVED: "ok",
  CALCULATED: "ok",
  PENDING_VALIDATION: "warn",
  CREATED: "warn",
  SENT: "warn",
  CRITICAL: "danger",
  WARNING: "warn",
  PLANNED: "warn",
  IN_TRANSIT: "warn",
  DRAFT: "warn",
  CONFIRMED: "warn",
  DELIVERED: "ok",
  ISSUED: "warn",
  PAID: "ok",
  PARTIALLY_RECEIVED: "warn",
  OPEN: "danger",
  CANCELLED: "neutral",
};

export function StatusBadge({ status }: { status: string }) {
  return <Badge tone={statusTones[status] ?? "neutral"}>{statusLabel(status)}</Badge>;
}

export function ErrorBanner({ error }: { error: unknown }) {
  if (!error) {
    return null;
  }
  const apiError = error instanceof ApiError ? error : null;
  return (
    <div className="banner banner-error" role="alert">
      <strong>{error instanceof Error ? error.message : "Erreur inattendue"}</strong>
      {apiError && apiError.violations.length > 0 && (
        <ul>
          {apiError.violations.map((violation) => (
            <li key={violation.field}>
              {violation.field} : {violation.message}
            </li>
          ))}
        </ul>
      )}
      {apiError?.requestId && <small>Référence : {apiError.requestId}</small>}
    </div>
  );
}

export function SuccessBanner({ message }: { message: string | null }) {
  return message ? (
    <div className="banner banner-ok" role="status">
      {message}
    </div>
  ) : null;
}

export function Loading({ loading }: { loading: boolean }) {
  return loading ? <p className="muted">Chargement…</p> : null;
}

export function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="field">
      <span>{label}</span>
      {children}
    </label>
  );
}

export function Missing({ note }: { note?: string | null }) {
  return (
    <span className="muted" title={note ?? undefined}>
      Non disponible
    </span>
  );
}

const VISIBLE_ROWS = 10;

export function DataTable({ children }: { children: ReactNode }) {
  const scroller = useRef<HTMLDivElement>(null);

  useLayoutEffect(() => {
    const container = scroller.current!;
    const table = container.querySelector("table")!;
    const fit = () => {
      const firstHiddenRow = table.tBodies[0]?.rows[VISIBLE_ROWS];
      container.style.maxHeight = firstHiddenRow ? `${firstHiddenRow.offsetTop}px` : "";
    };
    fit();
    const observer = new ResizeObserver(fit);
    observer.observe(table);
    return () => observer.disconnect();
  }, []);

  return (
    <div ref={scroller} className="table-scroll" tabIndex={0}>
      <table>{children}</table>
    </div>
  );
}
