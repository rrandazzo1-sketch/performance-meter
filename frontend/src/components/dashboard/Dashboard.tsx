"use client";

import { useCallback, useState } from "react";
import Link from "next/link";
import { motion } from "motion/react";
import { ArrowRight, Database, Info, Sparkles, UploadCloud } from "lucide-react";
import clsx from "clsx";
import { useCompany } from "@/lib/company-context";
import { api } from "@/lib/api";
import { useApi } from "@/lib/use-api";
import type { KpiResult, Status } from "@/lib/types";
import { fmtNumber, fmtPct, fmtPeriod, PERSPECTIVE_ORDER, STATUS_LABEL } from "@/lib/format";
import { Button, GlassCard, PageHeader, SectionTitle } from "@/components/ui/Glass";
import { CardSkeleton, EmptyState, ErrorState } from "@/components/ui/States";
import { StatusIcon } from "@/components/ui/Status";
import { ScoreGauge } from "@/components/charts/ScoreGauge";
import { ForecastLegend, ForecastRange, niceDomain } from "@/components/charts/ForecastRange";
import { PerspectiveCard } from "./PerspectiveCard";
import { KpiDrawer } from "./KpiDrawer";

export function Dashboard() {
  const { company, loading: companiesLoading, error: companiesError, version, refresh } = useCompany();
  const [asOf, setAsOf] = useState<string | undefined>(undefined);
  const [selected, setSelected] = useState<KpiResult | null>(null);
  const closeDrawer = useCallback(() => setSelected(null), []);
  const id = company?.id ?? null;

  const scorecard = useApi(id ? () => api.scorecard(id, asOf) : null, [id, asOf, version]);
  const forecast = useApi(id ? () => api.forecast(id, asOf) : null, [id, asOf, version]);

  if (companiesError) return <ErrorState message={companiesError} onRetry={() => void refresh()} />;
  if (!companiesLoading && !company) {
    return (
      <EmptyState title="Nessuna azienda configurata" icon={<Database size={22} />}
        action={<Link href="/dati#nuova-azienda"><Button variant="primary">Crea la prima azienda <ArrowRight size={14} /></Button></Link>}>
        Crea un&apos;azienda scegliendo un template di settore, poi carica bilanci e metriche operative: la scorecard si calcola automaticamente.
      </EmptyState>
    );
  }

  const sc = scorecard.data;
  const noData = scorecard.error?.status === 400 && /Nessun dato/.test(scorecard.error.message);

  return (
    <div>
      <PageHeader
        title="Panoramica"
        subtitle={company ? <>{company.name}{sc ? <> · dati al <b className="font-semibold text-ink">{fmtPeriod(sc.asOf)}</b></> : null}</> : " "}
        actions={sc && sc.availablePeriods.length > 1 && (
          <PeriodPicker periods={sc.availablePeriods} value={asOf ?? sc.asOf} onChange={setAsOf} />
        )}
      />

      {noData ? (
        <EmptyState title="Ancora nessun dato per questa azienda" icon={<UploadCloud size={22} />}
          action={<Link href="/dati"><Button variant="primary">Carica dati <ArrowRight size={14} /></Button></Link>}>
          Importa un CSV con bilanci (<code>fin.revenue</code>, <code>fin.ebit</code>…) e metriche (<code>SCRAP</code>, <code>CRM_ADOPT</code>…). I KPI vengono calcolati con le formule della tesi.
        </EmptyState>
      ) : scorecard.error ? (
        <ErrorState message={scorecard.error.message} details={scorecard.error.details} onRetry={scorecard.reload} />
      ) : !sc ? (
        <div className="grid grid-cols-1 gap-5">
          <div className="grid gap-5 lg:grid-cols-[minmax(0,1.1fr)_minmax(0,1.4fr)]"><CardSkeleton lines={4} /><CardSkeleton lines={4} /></div>
          <div className="grid gap-5 xl:grid-cols-2">{[0, 1, 2, 3].map((i) => <CardSkeleton key={i} lines={6} />)}</div>
        </div>
      ) : (
        <div className={clsx("grid gap-5 transition-opacity", scorecard.refreshing && "opacity-60")}>
          <div className="grid gap-5 lg:grid-cols-[minmax(0,1.05fr)_minmax(0,1.5fr)]">
            <GlassCard strong className="@container p-6">
              {/* layout in base alla larghezza della card, non della finestra: evita il testo schiacciato a ~1000 px */}
              <div className="flex flex-col items-center gap-6 @[26rem]:flex-row @[26rem]:items-center">
              <ScoreGauge score={sc.overallScore} />
              <div className="w-full min-w-0 flex-1">
                <p className="text-[11px] font-semibold uppercase tracking-[0.12em] text-ink-3">Indice di performance</p>
                <p className="mt-1 text-[14px] leading-relaxed text-ink-2">
                  Media pesata del raggiungimento dei target nelle 4 prospettive della Digital Balanced Scorecard.
                </p>
                <div className="mt-4 grid grid-cols-2 gap-2">
                  {(["GREEN", "YELLOW", "RED", "NO_DATA"] as Status[]).map((s) => (
                    <div key={s} className="flex items-center gap-2 rounded-xl bg-white/60 px-2.5 py-2">
                      <StatusIcon status={s} size={15} />
                      <span className="text-[17px] font-semibold tabular-nums text-ink">{sc.statusCounts[s] ?? 0}</span>
                      <span className="text-[11.5px] text-ink-2">{STATUS_LABEL[s]}</span>
                    </div>
                  ))}
                </div>
                {sc.dataCoverage < 60 ? (
                  <p className="mt-3 flex items-start gap-1.5 rounded-xl bg-[#fbb315]/12 px-2.5 py-2 text-[11.5px] leading-snug text-warning-ink">
                    <Info size={13} className="mt-px shrink-0" />
                    <span>Punteggio parziale: misurato solo sul <b>{fmtNumber(sc.dataCoverage, 0)}%</b> dei KPI attivi. <Link href="/dati" className="font-semibold underline underline-offset-2">Completa i dati</Link> per un indice affidabile.</span>
                  </p>
                ) : (
                  <p className="mt-3 flex items-center gap-1.5 text-[11.5px] text-ink-3">
                    <Info size={12} /> Copertura dati {fmtNumber(sc.dataCoverage, 0)}% dei KPI attivi
                  </p>
                )}
              </div>
              </div>
            </GlassCard>

            <GlassCard strong className="p-6">
              <SectionTitle eyebrow="Previsione a 12 mesi" title="Dove stanno andando i risultati"
                action={<Link href="/insights" className="flex items-center gap-1 text-[12.5px] font-medium text-accent hover:underline">Perché <ArrowRight size={13} /></Link>} />
              {forecast.loading ? <div className="space-y-5">{[0, 1, 2].map((i) => <div key={i} className="skeleton h-12" />)}</div>
                : forecast.error ? <p className="text-[12.5px] text-ink-2">Previsione non disponibile: {forecast.error.message}</p>
                : forecast.data && (() => {
                  const ts = forecast.data.targets;
                  const domain = niceDomain(ts.flatMap((t) => [t.p10Pct, t.p90Pct, t.predictedPct, t.referencePct, ...(t.currentPct !== null ? [t.currentPct] : [])]));
                  return (
                    <div className={clsx("space-y-4 transition-opacity", forecast.refreshing && "opacity-60")}>
                      {ts.map((t) => (
                        <div key={t.target}>
                          <div className="flex items-baseline justify-between gap-3">
                            <p className="text-[13px] font-medium text-ink">{t.label}</p>
                            <p className="text-[12px] text-ink-2 tabular-nums">
                              {t.currentPct !== null && <>da {fmtPct(t.currentPct)} → </>}
                              <b className="text-[15px] font-semibold text-ink">{fmtPct(t.predictedPct)}</b>
                              <span className="text-ink-3"> ({fmtPct(t.p10Pct)}–{fmtPct(t.p90Pct)})</span>
                            </p>
                          </div>
                          <ForecastRange current={t.currentPct} predicted={t.predictedPct} p10={t.p10Pct} p90={t.p90Pct} reference={t.referencePct} domain={domain} />
                        </div>
                      ))}
                      <ForecastLegend />
                      {forecast.data.warnings.length > 0 && (
                        <p className="flex items-start gap-1.5 rounded-xl bg-[#fbb315]/10 px-3 py-2 text-[11.5px] text-warning-ink">
                          <Sparkles size={13} className="mt-0.5 shrink-0" /> {forecast.data.warnings[0]}
                        </p>
                      )}
                    </div>
                  );
                })()}
            </GlassCard>
          </div>

          <div className="grid gap-5 xl:grid-cols-2">
            {PERSPECTIVE_ORDER.map((ps, i) => {
              const p = sc.perspectives.find((x) => x.perspective === ps);
              return p ? <PerspectiveCard key={ps} p={p} index={i} onSelect={setSelected} /> : null;
            })}
          </div>
          <p className="px-1 text-[11px] leading-relaxed text-ink-3">{sc.scoringNote}</p>
        </div>
      )}
      {id && <KpiDrawer companyId={id} kpi={selected} onClose={closeDrawer} />}
    </div>
  );
}

function PeriodPicker({ periods, value, onChange }: { periods: string[]; value: string; onChange: (p: string) => void }) {
  const shown = periods.slice(-6);
  return (
    <div className="glass flex rounded-full p-1" role="radiogroup" aria-label="Periodo di riferimento">
      {shown.map((p) => (
        <button key={p} role="radio" aria-checked={value === p} onClick={() => onChange(p)}
          className={clsx("relative rounded-full px-3 py-1.5 text-[12px] font-medium transition-colors", value === p ? "text-ink" : "text-ink-2 hover:text-ink")}>
          {value === p && <motion.span layoutId="period" className="absolute inset-0 rounded-full bg-white shadow-sm" transition={{ type: "spring", stiffness: 420, damping: 34 }} />}
          <span className="relative">{fmtPeriod(p)}</span>
        </button>
      ))}
    </div>
  );
}
