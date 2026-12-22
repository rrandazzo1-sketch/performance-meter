"use client";

import { useEffect, useState } from "react";
import { AnimatePresence, motion } from "motion/react";
import { BookOpen, Table2, LineChart as LineIcon, X } from "lucide-react";
import clsx from "clsx";
import type { KpiResult } from "@/lib/types";
import { api } from "@/lib/api";
import { useApi } from "@/lib/use-api";
import { fmtAchievement, fmtKpi, fmtPeriod, PERSPECTIVE_LABEL, QUALITY_LABEL } from "@/lib/format";
import { HistoryChart } from "@/components/charts/HistoryChart";
import { QualityTag, StatusBadge, TrendMark } from "@/components/ui/Status";
import { Skeleton } from "@/components/ui/States";

export function KpiDrawer({ companyId, kpi, onClose }: { companyId: number; kpi: KpiResult | null; onClose: () => void }) {
  useEffect(() => {
    if (!kpi) return;
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [kpi, onClose]);

  return (
    <AnimatePresence>
      {kpi && (
        <>
          <motion.div className="fixed inset-0 z-40 bg-[#e9e7f3]/40 backdrop-blur-[2px]" onClick={onClose}
            initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} />
          <motion.aside
            role="dialog" aria-modal="true" aria-label={kpi.name}
            className="glass-strong fixed bottom-3 right-3 top-3 z-50 flex w-[min(520px,calc(100vw-24px))] flex-col overflow-y-auto rounded-[28px] p-6"
            initial={{ x: 40, opacity: 0 }} animate={{ x: 0, opacity: 1 }} exit={{ x: 40, opacity: 0 }}
            transition={{ type: "spring", stiffness: 360, damping: 36 }}
          >
            <DrawerBody companyId={companyId} kpi={kpi} onClose={onClose} />
          </motion.aside>
        </>
      )}
    </AnimatePresence>
  );
}

function DrawerBody({ companyId, kpi, onClose }: { companyId: number; kpi: KpiResult; onClose: () => void }) {
  const [view, setView] = useState<"chart" | "table">("chart");
  const history = useApi(() => api.history(companyId, kpi.code), [companyId, kpi.code]);
  const pts = history.data?.points.filter((p) => p.value !== null) ?? [];

  return (
    <>
      <div className="mb-5 flex items-start justify-between gap-3">
        <div>
          <p className="text-[11px] font-semibold uppercase tracking-[0.12em] text-ink-3">{PERSPECTIVE_LABEL[kpi.perspective]} · {kpi.kind === "LEADING" ? "Leading" : "Lagging"}</p>
          <h3 className="mt-1 text-[20px] font-semibold tracking-tight text-ink">{kpi.name}</h3>
        </div>
        <button onClick={onClose} aria-label="Chiudi" className="rounded-full p-2 text-ink-2 hover:bg-black/[0.05]">
          <X size={18} />
        </button>
      </div>

      <div className="mb-5 grid grid-cols-3 gap-3">
        <Stat label={`Valore · ${fmtPeriod(kpi.period)}`} value={fmtKpi(kpi.value, kpi.unit)} />
        <Stat label={kpi.targetMax ? "Target (intervallo)" : "Target"} value={kpi.target === null ? "—" : kpi.targetMax ? `${fmtKpi(kpi.target, kpi.unit)}–${fmtKpi(kpi.targetMax, kpi.unit)}` : `${kpi.direction === "LOWER" ? "≤ " : "≥ "}${fmtKpi(kpi.target, kpi.unit)}`} />
        <Stat label="Raggiungimento" value={fmtAchievement(kpi.achievement)} />
      </div>
      <div className="mb-5 flex flex-wrap items-center gap-2">
        <StatusBadge status={kpi.status} />
        <TrendMark trend={kpi.trend} />
        <QualityTag quality={kpi.quality} />
        {kpi.previousValue !== null && (
          <span className="text-[11.5px] text-ink-3">prima: {fmtKpi(kpi.previousValue, kpi.unit)} ({fmtPeriod(kpi.previousPeriod)})</span>
        )}
      </div>
      {kpi.statusReason && <p className="mb-2 text-[12.5px] text-ink-2">{kpi.statusReason}</p>}
      {kpi.note && <p className="mb-5 rounded-xl bg-black/[0.03] px-3 py-2 text-[12px] text-ink-2">{kpi.note}</p>}

      <div className="mb-2 flex items-center justify-between">
        <p className="text-[13px] font-semibold text-ink">Andamento</p>
        <div className="flex rounded-full bg-black/[0.05] p-0.5" role="tablist">
          {([["chart", LineIcon, "Grafico"], ["table", Table2, "Tabella"]] as const).map(([v, Icon, label]) => (
            <button key={v} role="tab" aria-selected={view === v} onClick={() => setView(v)}
              className={clsx("flex items-center gap-1 rounded-full px-2.5 py-1 text-[11.5px] font-medium", view === v ? "bg-white text-ink shadow-sm" : "text-ink-2")}>
              <Icon size={12} /> {label}
            </button>
          ))}
        </div>
      </div>
      <div className="mb-6 rounded-2xl bg-white/55 p-3">
        {history.loading ? <Skeleton className="h-[220px]" /> : pts.length === 0 ? (
          <p className="py-10 text-center text-[12.5px] text-ink-3">Nessun valore storico: importa i dati per questo KPI.</p>
        ) : view === "chart" && history.data ? (
          pts.length === 1 ? (
            <p className="py-10 text-center text-[12.5px] text-ink-3">Un solo periodo disponibile ({fmtPeriod(pts[0].period)}): il grafico apparirà dal secondo periodo.</p>
          ) : <HistoryChart history={history.data} />
        ) : (
          <table className="w-full text-[12.5px]">
            <thead><tr className="text-left text-ink-3"><th className="py-1.5 font-medium">Periodo</th><th className="py-1.5 text-right font-medium">Valore</th><th className="py-1.5 text-right font-medium">Raggiung.</th><th className="py-1.5 pl-3 font-medium">Qualità</th></tr></thead>
            <tbody>
              {pts.map((p) => (
                <tr key={p.period} className="border-t border-hairline">
                  <td className="py-1.5">{fmtPeriod(p.period)}</td>
                  <td className="py-1.5 text-right tabular-nums">{fmtKpi(p.value, kpi.unit)}</td>
                  <td className="py-1.5 text-right tabular-nums">{fmtAchievement(p.achievement)}</td>
                  <td className="py-1.5 pl-3 text-ink-2">{p.quality ? QUALITY_LABEL[p.quality] : "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      <div className="rounded-2xl border border-white/80 bg-white/50 p-4">
        <p className="mb-1.5 flex items-center gap-1.5 text-[12px] font-semibold text-ink"><BookOpen size={14} className="text-accent" /> Come si calcola</p>
        <p className="font-mono text-[12px] leading-relaxed text-ink-2">{kpi.formula}</p>
        <p className="mt-2 text-[11px] text-ink-3">
          {kpi.direction === "LOWER" ? "Più basso è meglio" : "Più alto è meglio"}
          {kpi.thesisRef ? ` · Riferimento tesi: ${kpi.thesisRef}` : ""}
          {kpi.owner ? ` · Owner: ${kpi.owner}` : ""}
        </p>
      </div>
    </>
  );
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-2xl border border-white/80 bg-white/55 px-3 py-2.5">
      <p className="truncate text-[10.5px] text-ink-3">{label}</p>
      <p className="mt-0.5 text-[17px] font-semibold tracking-tight text-ink tabular-nums">{value}</p>
    </div>
  );
}
