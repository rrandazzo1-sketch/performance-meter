"use client";

import { useMemo, useState } from "react";
import { motion } from "motion/react";
import { ArrowUpRight, BookOpen, CircleDashed, CircleAlert, Clock, Gauge, Layers, OctagonAlert, Route, Workflow } from "lucide-react";
import clsx from "clsx";
import { useCompany } from "@/lib/company-context";
import { api } from "@/lib/api";
import { useApi } from "@/lib/use-api";
import type { DuPont, Forecast, KpiDefinition, Lever, Recommendation } from "@/lib/types";
import { fmtKpi, fmtNumber, fmtPct, fmtPeriod, fmtPp, PERSPECTIVE_LABEL } from "@/lib/format";
import { GlassCard, PageHeader, Pill, SectionTitle } from "@/components/ui/Glass";
import { CardSkeleton, EmptyState, ErrorState } from "@/components/ui/States";
import { DriverBars } from "@/components/charts/DriverBars";

const SEVERITY = {
  RED: { label: "Critico", Icon: OctagonAlert, cls: "bg-[#dc3c3d]/10 text-critical-ink", icon: "text-critical" },
  YELLOW: { label: "Attenzione", Icon: CircleAlert, cls: "bg-[#fbb315]/14 text-warning-ink", icon: "text-warning" },
  DATA_GAP: { label: "Dato mancante", Icon: CircleDashed, cls: "bg-black/[0.05] text-ink-2", icon: "text-nodata" },
} as const;

const PHASES = [
  { phase: 1, title: "Fase 1 · 0–6 mesi", subtitle: "Misurare e consolidare" },
  { phase: 2, title: "Fase 2 · 6–18 mesi", subtitle: "Integrare e automatizzare" },
  { phase: 3, title: "Fase 3 · 18–36 mesi", subtitle: "Scalare e innovare" },
];

export function Insights() {
  const { company, version } = useCompany();
  const id = company?.id ?? null;
  const recs = useApi(id ? () => api.recommendations(id, 12) : null, [id, version]);
  const levers = useApi(id ? () => api.levers(id) : null, [id, version]);
  const forecast = useApi(id ? () => api.forecast(id) : null, [id, version]);
  const dupont = useApi(id ? () => api.dupont(id) : null, [id, version]);
  const defs = useApi(() => api.definitions(), []);
  const names = useMemo(() => Object.fromEntries((defs.data ?? []).map((d: KpiDefinition) => [d.code, d.name])), [defs.data]);

  if (!company) return <EmptyState title="Seleziona un'azienda" />;

  return (
    <div>
      <PageHeader title="Insights e azioni"
        subtitle={<>Cosa fare, in che ordine e perché — {company.name}{recs.data ? <> · dati al {fmtPeriod(recs.data.asOf)}</> : null}</>} />

      <div className="grid items-start gap-5 xl:grid-cols-[minmax(0,1.35fr)_minmax(0,1fr)]">
        <div className="grid min-w-0 grid-cols-1 gap-5">
          {recs.error ? <ErrorState message={recs.error.message} onRetry={recs.reload} />
            : !recs.data ? <CardSkeleton lines={10} />
            : <RecommendationList items={recs.data.items} method={recs.data.method} names={names} />}
        </div>
        <div className="grid min-w-0 grid-cols-1 gap-5">
          {levers.data ? <LeverRanking levers={levers.data} /> : levers.error ? <ErrorState message={levers.error.message} /> : <CardSkeleton lines={6} />}
          {forecast.data ? <ForecastExplanation f={forecast.data} /> : forecast.error ? null : <CardSkeleton lines={6} />}
          {dupont.data && <DuPontCard d={dupont.data} />}
        </div>
      </div>
    </div>
  );
}

function RecommendationList({ items, method, names }: { items: Recommendation[]; method: string; names: Record<string, string> }) {
  const [phase, setPhase] = useState<number | null>(null);
  const shown = phase === null ? items : items.filter((i) => i.phase === phase);
  return (
    <GlassCard strong className="p-6">
      <SectionTitle eyebrow="Piano d'azione" title="Raccomandazioni prioritarie"
        description="Ordinate per gap dal target, leva causale della prospettiva (le fondamenta L&G pesano di più) e impatto previsto sul margine." />
      <div className="mb-4 flex flex-wrap gap-2" role="radiogroup" aria-label="Filtra per fase della roadmap">
        {[{ phase: null as number | null, title: "Tutte", n: items.length }, ...PHASES.map((p) => ({ ...p, n: items.filter((i) => i.phase === p.phase).length }))].map((p) => (
          <button key={String(p.phase)} role="radio" aria-checked={phase === p.phase} onClick={() => setPhase(p.phase)}
            className={clsx("rounded-full px-3 py-1.5 text-[12px] font-medium transition-colors",
              phase === p.phase ? "bg-ink text-white" : "bg-white/70 text-ink-2 hover:text-ink")}>
            {p.title} <span className={clsx("ml-1 tabular-nums", phase === p.phase ? "text-white/70" : "text-ink-3")}>{p.n}</span>
          </button>
        ))}
      </div>
      <ol className="space-y-3">
        {shown.map((r, i) => <RecommendationItem key={`${r.rank}-${r.title}`} r={r} index={i} names={names} />)}
        {shown.length === 0 && <li className="py-6 text-center text-[13px] text-ink-3">Nessuna azione in questa fase.</li>}
      </ol>
      <p className="mt-5 flex items-start gap-1.5 text-[11px] leading-relaxed text-ink-3"><BookOpen size={12} className="mt-0.5 shrink-0" /> {method}</p>
    </GlassCard>
  );
}

function RecommendationItem({ r, index, names }: { r: Recommendation; index: number; names: Record<string, string> }) {
  const s = SEVERITY[r.severity];
  const lever = r.expectedImpact;
  return (
    <motion.li initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: index * 0.04, duration: 0.4 }}
      className="rounded-2xl border border-white/80 bg-white/60 p-4">
      <div className="flex items-start gap-3">
        <span className="mt-0.5 flex size-7 shrink-0 items-center justify-center rounded-full bg-ink text-[12px] font-semibold text-white tabular-nums">{r.rank}</span>
        <div className="min-w-0 flex-1">
          <div className="mb-1.5 flex flex-wrap items-center gap-1.5">
            <span className={clsx("inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-medium", s.cls)}>
              <s.Icon size={12} className={s.icon} strokeWidth={2.4} /> {s.label}
            </span>
            <Pill>{PERSPECTIVE_LABEL[r.perspective]}</Pill>
            <span title={r.phaseLabel}><Pill><Clock size={11} /> {PHASES.find((p) => p.phase === r.phase)?.title ?? r.phaseLabel}</Pill></span>
            <Pill><Gauge size={11} /> Impegno {r.effort.toLowerCase()}</Pill>
          </div>
          <h3 className="text-[14.5px] font-semibold leading-snug tracking-tight text-ink">{r.title}</h3>
          <p className="mt-1 text-[12.5px] leading-relaxed text-ink-2">{r.description}</p>

          <div className="mt-3 flex flex-wrap items-center gap-x-4 gap-y-2 text-[11.5px]">
            {r.severity !== "DATA_GAP" && (
              <span className="text-ink-3">KPI: <span className="text-ink-2">{r.kpiCodes.map((c) => names[c] ?? c).join(", ")}</span></span>
            )}
            {lever && (
              <span className="inline-flex items-center gap-1 rounded-lg bg-[#257de0]/8 px-2 py-1 text-ink-2">
                <ArrowUpRight size={12} className="text-[#1f5fae]" />
                Portando {lever.kpiName} da {fmtKpi(lever.currentValue, lever.unit)} a {fmtKpi(lever.targetValue, lever.unit)}:
                <b className="tabular-nums text-ink">EBITDA {fmtPp(lever.deltaEbitdaPp)}</b>
                <span className="tabular-nums">· crescita {fmtPp(lever.deltaGrowthPp)}</span>
              </span>
            )}
          </div>
          {r.upstreamDrivers.length > 0 && (
            <p className="mt-2 flex items-center gap-1.5 text-[11.5px] text-ink-3">
              <Workflow size={12} className="text-accent" /> Dipende da: <span className="text-ink-2">{r.upstreamDrivers.map((c) => names[c] ?? c).join(", ")}</span>
            </p>
          )}
        </div>
      </div>
    </motion.li>
  );
}

function LeverRanking({ levers }: { levers: Lever[] }) {
  const top = levers.slice(0, 7);
  const max = Math.max(...top.map((l) => Math.abs(l.deltaEbitdaPp)), 0.1);
  return (
    <GlassCard className="p-6">
      <SectionTitle eyebrow="Dove rende di più intervenire" title="Leve a maggiore impatto"
        description="Effetto previsto sull'EBITDA margin a 12 mesi se il KPI raggiungesse il target (con effetti a catena)." />
      {top.length === 0 ? <p className="text-[12.5px] text-ink-3">Tutti i driver sono già al target.</p> : (
        <ul className="space-y-2.5">
          {top.map((l, i) => {
            const pos = l.deltaEbitdaPp >= 0;
            return (
              <li key={l.kpiCode} title={`ROS ${fmtPp(l.deltaRosPp)} · crescita ${fmtPp(l.deltaGrowthPp)}`}>
                <div className="mb-1 flex items-baseline justify-between gap-2 text-[12.5px]">
                  <span className="min-w-0 truncate font-medium text-ink">{l.kpiName}{l.currentImputed && <span className="ml-1 text-[10.5px] font-normal text-ink-3">(dato imputato)</span>}</span>
                  <span className="shrink-0 tabular-nums font-semibold text-ink">{fmtPp(l.deltaEbitdaPp)}</span>
                </div>
                <div className="flex items-center gap-2">
                  <div className="h-[8px] flex-1 rounded-full bg-black/[0.05]">
                    <motion.div className="h-full rounded-full" style={{ background: pos ? "var(--color-pos)" : "var(--color-neg)" }}
                      initial={{ width: 0 }} animate={{ width: `${(Math.abs(l.deltaEbitdaPp) / max) * 100}%` }}
                      transition={{ delay: i * 0.05, duration: 0.55, ease: [0.22, 1, 0.36, 1] }} />
                  </div>
                  <span className="w-[120px] shrink-0 text-right text-[11px] tabular-nums text-ink-3">{fmtKpi(l.currentValue, l.unit)} → {fmtKpi(l.targetValue, l.unit)}</span>
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </GlassCard>
  );
}

function ForecastExplanation({ f }: { f: Forecast }) {
  const [idx, setIdx] = useState(0);
  const t = f.targets[idx];
  const sum = t.drivers.reduce((a, d) => a + d.contributionPp, 0);
  return (
    <GlassCard className="p-6">
      <SectionTitle eyebrow="Explainability" title="Cosa spiega la previsione"
        description="Scostamento della previsione rispetto a un'azienda mediana del settore, attribuito ai gruppi di driver (valori di Shapley)." />
      <div className="mb-4 flex flex-wrap gap-1 rounded-full bg-black/[0.04] p-1" role="tablist">
        {f.targets.map((x, i) => (
          <button key={x.target} role="tab" aria-selected={i === idx} onClick={() => setIdx(i)}
            className={clsx("flex-1 rounded-full px-2 py-1 text-[11.5px] font-medium", i === idx ? "bg-white text-ink shadow-sm" : "text-ink-2")}>
            {x.label.replace(" a 12 mesi", "")}
          </button>
        ))}
      </div>
      <div className="mb-4 grid grid-cols-3 gap-2 text-center">
        <Mini label="Azienda mediana" value={fmtPct(t.referencePct)} />
        <Mini label="Effetto driver" value={fmtPp(sum)} />
        <Mini label="Previsione" value={fmtPct(t.predictedPct)} strong />
      </div>
      <DriverBars drivers={t.drivers} limit={8} />
      <p className="mt-4 flex items-start gap-1.5 text-[11px] leading-relaxed text-ink-3"><Layers size={12} className="mt-0.5 shrink-0" /> {f.disclaimer}</p>
    </GlassCard>
  );
}

function DuPontCard({ d }: { d: DuPont }) {
  const f = d.factors;
  const complete = f.roe !== null;
  return (
    <GlassCard className="p-6">
      <SectionTitle eyebrow={`Analisi DuPont · ${fmtPeriod(d.period)}`} title="Da dove nasce il ROE" />
      {complete ? (
        <div className="flex flex-wrap items-center gap-2 text-center">
          <Mini label="Margine netto" value={fmtPct((f.netMargin ?? 0) * 100)} />
          <span className="text-ink-3">×</span>
          <Mini label="Rotazione attivo" value={`${fmtNumber(f.assetTurnover)}×`} />
          <span className="text-ink-3">×</span>
          <Mini label="Leva finanziaria" value={`${fmtNumber(f.equityMultiplier)}×`} />
          <span className="text-ink-3">=</span>
          <Mini label="ROE" value={fmtPct((f.roe ?? 0) * 100)} strong />
        </div>
      ) : (
        <p className="flex items-start gap-2 text-[12.5px] leading-relaxed text-ink-2">
          <Route size={14} className="mt-0.5 shrink-0 text-accent" />
          {d.note ?? "Dati insufficienti."} Carica <code className="text-[11.5px]">fin.net_income</code> e <code className="text-[11.5px]">fin.total_assets</code> per attivarla.
          {f.operatingMargin !== null && <> Margine operativo disponibile: <b className="tabular-nums">{fmtPct(f.operatingMargin * 100)}</b>.</>}
        </p>
      )}
    </GlassCard>
  );
}

function Mini({ label, value, strong }: { label: string; value: string; strong?: boolean }) {
  return (
    <div className={clsx("flex-1 rounded-xl px-2.5 py-2", strong ? "bg-ink text-white" : "bg-white/65")}>
      <p className={clsx("text-[10.5px]", strong ? "text-white/70" : "text-ink-3")}>{label}</p>
      <p className="text-[15px] font-semibold tabular-nums">{value}</p>
    </div>
  );
}
