import type { DataQuality, Perspective, Status } from "./types";

const nf = (digits: number) =>
  new Intl.NumberFormat("it-IT", { minimumFractionDigits: 0, maximumFractionDigits: digits });

/** Cifre decimali adatte alla grandezza del valore. */
function digitsFor(v: number, unit?: string): number {
  if (unit === "€") return 0;
  const a = Math.abs(v);
  if (a >= 1000) return 0;
  if (a >= 100) return 1;
  if (a >= 10) return 1;
  return 2;
}

export function fmtNumber(v: number | null | undefined, digits?: number): string {
  if (v === null || v === undefined || Number.isNaN(v)) return "—";
  return nf(digits ?? digitsFor(v)).format(v);
}

/** Valore KPI con unità (%, gg, €, punteggi). */
export function fmtKpi(v: number | null | undefined, unit: string): string {
  if (v === null || v === undefined) return "—";
  const n = fmtNumber(v, digitsFor(v, unit));
  switch (unit) {
    case "%":
      return `${n}%`;
    case "€":
      return `${n} €`;
    case "giorni":
      return `${n} gg`;
    case "ore":
      return `${n} h`;
    case "h/anno":
      return `${n} h/anno`;
    case "n/anno":
      return `${n}/anno`;
    case "/5":
      return `${n}/5`;
    case "x":
      return `${n}×`;
    default:
      return n;
  }
}

export function unitSuffix(unit: string): string {
  if (unit === "%") return "%";
  if (unit === "giorni") return " gg";
  if (unit === "€") return " €";
  if (unit === "ore") return " h";
  if (unit === "h/anno") return " h/anno";
  if (unit === "n/anno") return "/anno";
  if (unit === "/5") return "/5";
  if (unit === "x") return "×";
  return "";
}

export function fmtPct(v: number | null | undefined, digits = 1): string {
  return v === null || v === undefined ? "—" : `${nf(digits).format(v)}%`;
}

export function fmtPp(v: number, digits = 2): string {
  const s = nf(digits).format(Math.abs(v));
  if (Math.abs(v) < 0.005) return `±0 pp`;
  return `${v > 0 ? "+" : "−"}${s} pp`;
}

export function fmtAchievement(a: number | null | undefined): string {
  return a === null || a === undefined ? "—" : `${nf(0).format(a * 100)}%`;
}

export const PERSPECTIVE_LABEL: Record<Perspective, string> = {
  FINANCIAL: "Finanziaria",
  CUSTOMER: "Cliente",
  INTERNAL_PROCESS: "Processi interni",
  LEARNING_GROWTH: "Apprendimento e crescita",
};

export const PERSPECTIVE_ORDER: Perspective[] = ["FINANCIAL", "CUSTOMER", "INTERNAL_PROCESS", "LEARNING_GROWTH"];

export const STATUS_LABEL: Record<Status, string> = {
  GREEN: "In linea",
  YELLOW: "Attenzione",
  RED: "Critico",
  NO_DATA: "Senza dato",
  NO_TARGET: "Senza target",
};

export const QUALITY_LABEL: Record<DataQuality, string> = {
  MEASURED: "Misurato",
  REPORTED: "Da bilancio/report",
  ESTIMATED: "Stimato",
  PROSPECTIVE: "Prospettico",
  IMPUTED: "Imputato",
};

export function fmtDate(iso: string): string {
  return new Intl.DateTimeFormat("it-IT", { dateStyle: "medium", timeStyle: "short" }).format(new Date(iso));
}

/** "2025-H1" → "1° sem. 2025" ecc. */
export function fmtPeriod(p: string | null | undefined): string {
  if (!p) return "—";
  const m = /^(\d{4})(?:-(H[12]|Q[1-4]|\d{2}))?$/.exec(p);
  if (!m) return p;
  const [, y, s] = m;
  if (!s) return y;
  if (s.startsWith("H")) return `${s[1]}° sem. ${y}`;
  if (s.startsWith("Q")) return `${s[1]}° trim. ${y}`;
  const month = new Intl.DateTimeFormat("it-IT", { month: "short" }).format(new Date(Number(y), Number(s) - 1, 1));
  return `${month} ${y}`;
}
