"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import Link from "next/link";
import { AnimatePresence, motion } from "motion/react";
import { ArrowRight, GitBranch, RotateCcw, Target, Timer, Zap } from "lucide-react";
import clsx from "clsx";
import { useCompany } from "@/lib/company-context";
import { api, ApiError } from "@/lib/api";
import { useApi } from "@/lib/use-api";
import type { FeatureValue, KpiConfig, WhatIf } from "@/lib/types";
import { fmtKpi, fmtNumber, fmtPct, fmtPp } from "@/lib/format";
import { Button, GlassCard, PageHeader, SectionTitle } from "@/components/ui/Glass";
import { CardSkeleton, EmptyState, ErrorState } from "@/components/ui/States";
import { DriverBars } from "@/components/charts/DriverBars";
import { ForecastRange, niceDomain } from "@/components/charts/ForecastRange";

const GROUP_ORDER: { title: string; groups: string[] }[] = [
  { title: "Apprendimento e crescita", groups: ["competenze", "adozione", "dati", "investimenti"] },
  { title: "Processi interni", groups: ["workflow", "efficienza"] },
  { title: "Cliente e canale", groups: ["cliente", "canale"] },
];

export function Simulator() {
  const { company, version } = useCompany();
  const id = company?.id ?? null;
  const forecast = useApi(id ? () => api.forecast(id) : null, [id, version]);
  const config = useApi(id ? () => api.kpiConfig(id) : null, [id, version]);

  if (!company) return <EmptyState title="Seleziona un'azienda">Il simulatore lavora sui dati dell&apos;azienda selezionata.</EmptyState>;
  return (
    <div>
      <PageHeader title="Simulatore What-If"
        subtitle="Muovi le leve digitali e operative: il motore propaga l'effetto lungo la strategy map e ricalcola la previsione a 12 mesi in tempo reale." />
      {forecast.error ? (
        <ErrorState message={forecast.error.message} onRetry={forecast.reload} />
      ) : !forecast.data ? (
        <div className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.15fr)]"><CardSkeleton lines={10} /><CardSkeleton lines={8} /></div>
      ) : (
        <SimulatorBody key={`${id}-${version}`} companyId={company.id} inputs={forecast.data.inputs} configs={config.data ?? []} />
      )}
    </div>
  );
}

function SimulatorBody({ companyId, inputs, configs }: { companyId: number; inputs: FeatureValue[]; configs: KpiConfig[] }) {
  const drivers = useMemo(() => inputs.filter((i) => i.controllable && i.kpiCode), [inputs]);
  const base = useMemo(() => Object.fromEntries(drivers.map((d) => [d.feature, d.valueInKpiUnits])), [drivers]);
  const targets = useMemo(() => Object.fromEntries(configs.filter((c) => c.target !== null).map((c) => [c.kpiCode, c.target as number])), [configs]);

  const [values, setValues] = useState<Record<string, number>>(base);
  const [propagate, setPropagate] = useState(true);
  const [result, setResult] = useState<WhatIf | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const abortRef = useRef<AbortController | null>(null);

  const changes = useMemo(() => {
    const c: Record<string, number> = {};
    for (const d of drivers) {
      if (Math.abs(values[d.feature] - base[d.feature]) > 1e-9) c[d.kpiCode as string] = values[d.feature];
    }
    return c;
  }, [values, base, drivers]);
  const changed = Object.keys(changes).length > 0;

  // debounce + annullamento della richiesta precedente: lo slider resta fluido
  useEffect(() => {
    const payload = Object.keys(changes).length ? changes : { [drivers[0].kpiCode as string]: base[drivers[0].feature] };
    const t = setTimeout(() => {
      abortRef.current?.abort();
      const ctrl = new AbortController();
      abortRef.current = ctrl;
      setPending(true);
      api.whatIf(companyId, payload, propagate, ctrl.signal)
        .then((r) => { setResult(r); setError(null); })
        .catch((e: unknown) => {
          if (e instanceof DOMException && e.name === "AbortError") return;
          setError(e instanceof ApiError ? e.message : "Errore inatteso");
        })
        .finally(() => { if (abortRef.current === ctrl) setPending(false); });
    }, 90);
    return () => clearTimeout(t);
  }, [changes, propagate, companyId, drivers, base]);

  const setAll = (fn: (d: FeatureValue) => number) =>
    setValues(Object.fromEntries(drivers.map((d) => [d.feature, clamp(fn(d), d.minInKpiUnits, d.maxInKpiUnits)])));

  const propagatedSet = new Set(result?.changedDrivers.filter((c) => c.propagated).map((c) => c.feature) ?? []);
  const propagatedTo = Object.fromEntries((result?.changedDrivers ?? []).filter((c) => c.propagated).map((c) => [c.feature, c.to]));

  return (
    <div className="grid items-start gap-5 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.15fr)]">
      {/* ---------- leve ---------- */}
      <GlassCard className="min-w-0 p-5">
        <div className="mb-4 flex flex-wrap items-center gap-2">
          <Button onClick={() => setAll((d) => targets[d.kpiCode as string] ?? base[d.feature])}>
            <Target size={14} /> Porta tutto al target
          </Button>
          <Button variant="ghost" onClick={() => setValues(base)} disabled={!changed}>
            <RotateCcw size={14} /> Ripristina
          </Button>
          <label className="ml-auto flex cursor-pointer select-none items-center gap-2 text-[12.5px] text-ink-2">
            <GitBranch size={14} className="text-accent" /> Propaga effetti
            <Toggle checked={propagate} onChange={setPropagate} label="Propaga effetti lungo la strategy map" />
          </label>
        </div>
        {GROUP_ORDER.map(({ title, groups }) => {
          const ds = drivers.filter((d) => groups.includes(d.group));
          if (!ds.length) return null;
          return (
            <section key={title} className="mb-2">
              <p className="mb-1 mt-3 px-1 text-[11px] font-semibold uppercase tracking-[0.12em] text-ink-3">{title}</p>
              {ds.map((d) => (
                <DriverSlider key={d.feature} d={d} value={values[d.feature]} base={base[d.feature]}
                  target={targets[d.kpiCode as string]} propagatedTo={propagatedSet.has(d.feature) ? propagatedTo[d.feature] : undefined}
                  onChange={(v) => setValues((s) => ({ ...s, [d.feature]: v }))} />
              ))}
            </section>
          );
        })}
      </GlassCard>

      {/* ---------- risultati ---------- */}
      <div className="grid min-w-0 grid-cols-1 gap-5 lg:sticky lg:top-4">
        <GlassCard strong className={clsx("p-6 transition-opacity", pending && result && "opacity-80")}>
          <SectionTitle eyebrow="Scenario vs situazione attuale" title="Effetto previsto a 12 mesi"
            action={result && (
              <span className="inline-flex items-center gap-1 rounded-full bg-white/70 px-2 py-1 text-[11px] text-ink-2" title="Tempo di calcolo del motore (propagazione + inferenza + spiegazione Shapley)">
                <Timer size={12} /> {fmtNumber(result.computeMicros / 1000, 1)} ms
              </span>
            )} />
          {error && <p className="mb-3 rounded-xl bg-[#dc3c3d]/8 px-3 py-2 text-[12px] text-critical-ink">{error}</p>}
          {!result ? <div className="space-y-4">{[0, 1, 2].map((i) => <div key={i} className="skeleton h-20" />)}</div> : (
            <TargetResults result={result} changed={changed} />
          )}
        </GlassCard>

        {result && changed && (
          <GlassCard className="p-6">
            <SectionTitle title="Perché cambia" description="Contributo di ogni gruppo di leve alla variazione dell'EBITDA margin (Shapley esatto: i contributi sommano alla variazione totale)." />
            <DriverBars drivers={result.targets[0].drivers} />
            {result.changedDrivers.some((c) => c.propagated) && (
              <div className="mt-5 border-t border-hairline pt-4">
                <p className="mb-2 flex items-center gap-1.5 text-[12.5px] font-semibold text-ink"><Zap size={14} className="text-accent" /> Effetti a catena (strategy map)</p>
                <ul className="grid gap-1 sm:grid-cols-2">
                  {result.changedDrivers.filter((c) => c.propagated).map((c) => (
                    <li key={c.feature} className="flex items-center justify-between gap-2 rounded-lg bg-white/55 px-2.5 py-1.5 text-[12px]">
                      <span className="truncate text-ink-2">{c.label}</span>
                      <span className="shrink-0 tabular-nums text-ink">{fmtNumber(c.from)} → <b>{fmtNumber(c.to)}</b></span>
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </GlassCard>
        )}
        <p className="px-1 text-[11px] leading-relaxed text-ink-3">
          Stime direzionali da un modello addestrato su un panel sintetico calibrato sulla tesi. Per tradurre lo scenario in azioni vedi{" "}
          <Link href="/insights" className="font-medium text-accent hover:underline">Insights e azioni <ArrowRight size={11} className="inline" /></Link>
        </p>
      </div>
    </div>
  );
}

function TargetResults({ result, changed }: { result: WhatIf; changed: boolean }) {
  const domain = niceDomain(result.targets.flatMap((t) => [t.baselinePct, t.scenarioPct, t.scenarioP10Pct, t.scenarioP90Pct]));
  return (
    <div className="space-y-5">
      {result.targets.map((t) => {
        const up = t.deltaPp > 0.005;
        const down = t.deltaPp < -0.005;
        return (
          <div key={t.target}>
            <div className="flex items-end justify-between gap-3">
              <div>
                <p className="text-[13px] font-medium text-ink">{t.label}</p>
                <p className="text-[11.5px] text-ink-3 tabular-nums">oggi previsto {fmtPct(t.baselinePct)} · intervallo scenario {fmtPct(t.scenarioP10Pct)}–{fmtPct(t.scenarioP90Pct)}</p>
              </div>
              <div className="text-right">
                <AnimatedNumber value={t.scenarioPct} className="text-[24px] font-semibold leading-none tracking-[-0.02em] text-ink" suffix="%" />
                <AnimatePresence mode="popLayout">
                  {changed && (
                    <motion.p key={Math.sign(t.deltaPp)} initial={{ opacity: 0, y: 4 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0 }}
                      className={clsx("mt-1 text-[12px] font-semibold tabular-nums", up ? "text-[#1f5fae]" : down ? "text-critical-ink" : "text-ink-3")}>
                      {fmtPp(t.deltaPp)}
                    </motion.p>
                  )}
                </AnimatePresence>
              </div>
            </div>
            <ForecastRange current={null} predicted={t.scenarioPct} p10={t.scenarioP10Pct} p90={t.scenarioP90Pct} reference={t.baselinePct} domain={domain} />
          </div>
        );
      })}
      <p className="text-[11px] text-ink-3">Punto blu: scenario · banda: intervallo P10–P90 · tacca grigia: previsione senza interventi.</p>
    </div>
  );
}

function DriverSlider({ d, value, base, target, propagatedTo, onChange }: {
  d: FeatureValue; value: number; base: number; target?: number; propagatedTo?: number; onChange: (v: number) => void;
}) {
  const min = d.minInKpiUnits;
  const max = d.maxInKpiUnits;
  const step = stepFor(max - min);
  const pct = ((value - min) / (max - min)) * 100;
  const moved = Math.abs(value - base) > 1e-9;
  const unit = d.unit ?? "";
  return (
    <div className={clsx("rounded-2xl px-3 py-2.5 transition-colors", moved ? "bg-accent-soft/55" : "hover:bg-white/50")}>
      <div className="mb-1 flex items-baseline justify-between gap-3">
        <label htmlFor={`s-${d.feature}`} className="min-w-0 truncate text-[13px] font-medium text-ink">
          {d.label}
          {d.imputed && <span className="ml-1.5 rounded border border-dashed border-ink-3/50 px-1 text-[10px] font-medium text-ink-3" title="Nessun dato: valore mediano di riferimento">imputato</span>}
        </label>
        <span className="shrink-0 text-[13px] tabular-nums text-ink">
          {moved && <span className="mr-1 text-ink-3 line-through decoration-ink-3/50">{fmtKpi(base, unit)}</span>}
          <b className="font-semibold">{fmtKpi(value, unit)}</b>
        </span>
      </div>
      <div className="relative">
        <input id={`s-${d.feature}`} type="range" className="pm-range" min={min} max={max} step={step} value={value}
          style={{ ["--pm-fill" as string]: `${pct}%` }}
          onChange={(e) => onChange(Number(e.target.value))}
          aria-valuetext={fmtKpi(value, unit)} />
        {target !== undefined && target >= min && target <= max && (
          <button type="button" onClick={() => onChange(target)} title={`Imposta al target (${fmtKpi(target, unit)})`}
            className="absolute top-[15px] h-2.5 w-2.5 -translate-x-1/2 rounded-full border-2 border-white bg-ink-3/70 hover:bg-accent"
            style={{ left: `calc(11px + (100% - 22px) * ${(target - min) / (max - min)})` }}
            aria-label={`Imposta ${d.label} al target`} />
        )}
      </div>
      <div className="mt-0.5 flex justify-between text-[10.5px] text-ink-3">
        <span>{d.kpiCode}{target !== undefined && ` · target ${fmtKpi(target, unit)}`}</span>
        {propagatedTo !== undefined && !moved && (
          <span className="font-medium text-accent">effetto a catena → {fmtKpi(propagatedTo, unit)}</span>
        )}
      </div>
    </div>
  );
}

function AnimatedNumber({ value, suffix, className }: { value: number; suffix?: string; className?: string }) {
  return (
    <motion.p key={value.toFixed(2)} initial={{ opacity: 0.4, y: -3 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.25 }}
      className={clsx("tabular-nums", className)}>
      {fmtNumber(value, 1)}{suffix}
    </motion.p>
  );
}

function Toggle({ checked, onChange, label }: { checked: boolean; onChange: (v: boolean) => void; label: string }) {
  return (
    <button type="button" role="switch" aria-checked={checked} aria-label={label} onClick={() => onChange(!checked)}
      className={clsx("relative h-[22px] w-[38px] rounded-full transition-colors", checked ? "bg-accent" : "bg-black/15")}>
      <motion.span layout transition={{ type: "spring", stiffness: 600, damping: 34 }}
        className={clsx("absolute top-[2px] size-[18px] rounded-full bg-white shadow", checked ? "right-[2px]" : "left-[2px]")} />
    </button>
  );
}

function stepFor(span: number): number {
  if (span <= 5) return 0.01;
  if (span <= 20) return 0.1;
  return 0.5;
}

function clamp(v: number, lo: number, hi: number) {
  return Math.max(lo, Math.min(hi, v));
}
