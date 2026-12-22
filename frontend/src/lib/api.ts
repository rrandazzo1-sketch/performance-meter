// Client tipizzato: il browser parla solo con il proxy Next (/api/pm/*), che aggiunge le credenziali lato server.

import type {
  Company, DuPont, Forecast, ImportReport, ImportSummary, KpiConfig, KpiDefinition, KpiHistory, Lever,
  ProblemDetail, Recommendations, Scorecard, SurveyResult, Template, WhatIf,
} from "./types";

export class ApiError extends Error {
  constructor(public status: number, message: string, public details: string[] = []) {
    super(message);
  }
}

const BASE = "/api/pm";
const TIMEOUT_MS = 20_000;

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const signal = init.signal ?? AbortSignal.timeout(TIMEOUT_MS);
  let res: Response;
  try {
    res = await fetch(`${BASE}${path}`, { ...init, signal, cache: "no-store" });
  } catch (e) {
    if (e instanceof DOMException && e.name === "AbortError") throw e;
    if (e instanceof DOMException && e.name === "TimeoutError") {
      throw new ApiError(504, "Il server non ha risposto in tempo. Riprova tra qualche secondo.");
    }
    throw new ApiError(0, "Impossibile contattare il server. Verifica la connessione.");
  }
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  const body = text ? safeJson(text) : null;
  if (!res.ok) {
    const p = (body ?? {}) as ProblemDetail;
    throw new ApiError(res.status, p.detail || p.title || `Errore ${res.status}`, p.errors ?? []);
  }
  return body as T;
}

function safeJson(text: string): unknown {
  try {
    return JSON.parse(text);
  } catch {
    return { detail: text.slice(0, 300) };
  }
}

const json = (method: string, body: unknown): RequestInit => ({
  method,
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify(body),
});

const qs = (params: Record<string, string | number | undefined | null>) => {
  const s = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) if (v !== undefined && v !== null && v !== "") s.set(k, String(v));
  const q = s.toString();
  return q ? `?${q}` : "";
};

export const api = {
  companies: () => request<Company[]>("/companies"),
  createCompany: (body: { name: string; sector?: string; templateCode: string; marketGrowth?: number }) =>
    request<Company>("/companies", json("POST", body)),
  deleteCompany: (id: number) => request<void>(`/companies/${id}`, { method: "DELETE" }),
  templates: () => request<Template[]>("/templates"),
  definitions: () => request<KpiDefinition[]>("/kpi-definitions"),
  kpiConfig: (id: number) => request<KpiConfig[]>(`/companies/${id}/kpi-config`),
  updateKpiConfig: (id: number, updates: Partial<KpiConfig>[]) =>
    request<KpiConfig[]>(`/companies/${id}/kpi-config`, json("PUT", updates)),

  scorecard: (id: number, asOf?: string, signal?: AbortSignal) =>
    request<Scorecard>(`/companies/${id}/scorecard${qs({ asOf })}`, { signal }),
  history: (id: number, code: string) => request<KpiHistory>(`/companies/${id}/kpis/${encodeURIComponent(code)}/history`),
  dupont: (id: number) => request<DuPont>(`/companies/${id}/dupont`),
  forecast: (id: number, asOf?: string) => request<Forecast>(`/companies/${id}/forecast${qs({ asOf })}`),
  whatIf: (id: number, changes: Record<string, number>, propagate: boolean, signal?: AbortSignal) =>
    request<WhatIf>(`/companies/${id}/what-if`, { ...json("POST", { changes, propagate }), signal }),
  levers: (id: number) => request<Lever[]>(`/companies/${id}/levers`),
  recommendations: (id: number, limit = 10) => request<Recommendations>(`/companies/${id}/recommendations${qs({ limit })}`),

  importFile: (id: number, file: File, dryRun: boolean) => {
    const fd = new FormData();
    fd.append("file", file);
    return request<ImportReport>(`/companies/${id}/imports${qs({ dryRun: String(dryRun) })}`, { method: "POST", body: fd });
  },
  imports: (id: number) => request<ImportSummary[]>(`/companies/${id}/imports`),
  survey: (id: number, body: { period: string; type: "NPS_0_10" | "LIKERT_1_5"; responses: number[] }) =>
    request<SurveyResult>(`/companies/${id}/surveys`, json("POST", body)),
};
