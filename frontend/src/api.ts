import type { Violation } from "./types";

const BASE = "/api";

export class ApiError extends Error {
  readonly status: number;
  readonly violations: Violation[];
  readonly requestId?: string;

  constructor(status: number, message: string, violations: Violation[] = [], requestId?: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.violations = violations;
    this.requestId = requestId;
  }
}

let currentUser = "";
let tokenProvider: () => Promise<string | undefined> = async () => undefined;

export function setTokenProvider(provider: typeof tokenProvider): void {
  tokenProvider = provider;
}

// X-User reste envoyé pour la traçabilité des services qui ne valident pas encore le jeton.
export function setCurrentUser(user: string): void {
  currentUser = user.replace(/[^\x20-\x7E]/g, "").trim();
}

export async function toApiError(response: Response): Promise<ApiError> {
  const text = await response.text();
  try {
    const body = JSON.parse(text) as { message?: string; violations?: Violation[]; requestId?: string };
    return new ApiError(
      response.status,
      body.message ?? `Erreur ${response.status}`,
      body.violations ?? [],
      body.requestId,
    );
  } catch {
    return new ApiError(response.status, text || `Erreur ${response.status}`);
  }
}

async function send(method: string, path: string, body?: unknown): Promise<Response> {
  const headers: Record<string, string> = { Accept: "application/json" };
  if (body !== undefined) {
    headers["Content-Type"] = "application/json";
  }
  if (currentUser) {
    headers["X-User"] = currentUser;
  }
  const token = await tokenProvider();
  if (token) {
    headers["Authorization"] = `Bearer ${token}`;
  }
  let response: Response;
  try {
    response = await fetch(`${BASE}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, "Serveur injoignable : vérifiez la connexion");
  }
  if (!response.ok) {
    throw await toApiError(response);
  }
  return response;
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const response = await send(method, path, body);
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export const get = <T>(path: string) => request<T>("GET", path);
export const post = <T>(path: string, body?: unknown) => request<T>("POST", path, body);
export const put = <T>(path: string, body?: unknown) => request<T>("PUT", path, body);
export const patch = <T>(path: string, body?: unknown) => request<T>("PATCH", path, body);

export function fileNameFrom(contentDisposition: string | null, fallback: string): string {
  const match = contentDisposition?.match(/filename="?([^";]+)"?/i);
  return match ? match[1] : fallback;
}

export async function download(path: string, fallbackName: string): Promise<string> {
  const response = await send("GET", path);
  const name = fileNameFrom(response.headers.get("Content-Disposition"), fallbackName);
  const url = URL.createObjectURL(await response.blob());
  const link = document.createElement("a");
  link.href = url;
  link.download = name;
  link.click();
  URL.revokeObjectURL(url);
  return name;
}
