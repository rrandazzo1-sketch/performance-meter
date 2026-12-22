"use client";

import { motion } from "motion/react";
import { fmtPct } from "@/lib/format";

/**
 * Previsione puntuale con intervallo P10–P90 su un asse comune, valore attuale e mediana di riferimento.
 * Tutti i valori sono anche scritti in chiaro accanto (nessun dato solo nel grafico).
 */
export function ForecastRange({ current, predicted, p10, p90, reference, domain }: {
  current: number | null;
  predicted: number;
  p10: number;
  p90: number;
  reference?: number;
  domain: [number, number];
}) {
  const [d0, d1] = domain;
  const x = (v: number) => `${((Math.max(d0, Math.min(d1, v)) - d0) / (d1 - d0)) * 100}%`;
  return (
    <div className="relative mt-3 h-10" role="img"
      aria-label={`Previsione ${fmtPct(predicted)}, intervallo ${fmtPct(p10)}–${fmtPct(p90)}${current !== null ? `, attuale ${fmtPct(current)}` : ""}`}>
      {/* asse */}
      <div className="absolute left-0 right-0 top-[18px] h-px bg-axis/70" />
      {d0 < 0 && d1 > 0 && <div className="absolute top-[10px] h-[17px] w-px bg-ink-3/40" style={{ left: x(0) }} title="0%" />}
      {/* banda P10–P90 */}
      <motion.div
        className="absolute top-[12px] h-[13px] rounded-full bg-series-1/18 ring-1 ring-series-1/30"
        initial={false}
        animate={{ left: x(p10), width: `calc(${x(p90)} - ${x(p10)})` }}
        transition={{ type: "spring", stiffness: 260, damping: 30 }}
      />
      {/* riferimento (mediana del panel) */}
      {reference !== undefined && (
        <div className="absolute top-[9px] h-[19px] w-[1.5px] rounded-full bg-ink-3/60" style={{ left: x(reference) }} title={`Mediana di riferimento ${fmtPct(reference)}`} />
      )}
      {/* attuale */}
      {current !== null && (
        <div className="absolute top-[12px] size-[13px] -translate-x-1/2 rotate-45 rounded-[3px] border-2 border-ink-2 bg-white"
          style={{ left: x(current) }} title={`Attuale ${fmtPct(current)}`} />
      )}
      {/* previsione */}
      <motion.div
        className="absolute top-[9px] size-[19px] -translate-x-1/2 rounded-full border-[3px] border-white bg-series-1 shadow-[0_2px_8px_rgba(37,125,224,0.35)]"
        initial={false}
        animate={{ left: x(predicted) }}
        transition={{ type: "spring", stiffness: 260, damping: 28 }}
        title={`Previsione ${fmtPct(predicted)}`}
      />
      <span className="absolute top-[30px] -translate-x-0 text-[10px] tabular-nums text-ink-3" style={{ left: 0 }}>{fmtPct(d0, 0)}</span>
      <span className="absolute right-0 top-[30px] text-[10px] tabular-nums text-ink-3">{fmtPct(d1, 0)}</span>
    </div>
  );
}

export function ForecastLegend() {
  return (
    <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-[11px] text-ink-2">
      <span className="inline-flex items-center gap-1.5"><span className="size-[10px] rounded-full bg-series-1" /> Previsione</span>
      <span className="inline-flex items-center gap-1.5"><span className="h-[8px] w-4 rounded-full bg-series-1/18 ring-1 ring-series-1/30" /> Intervallo P10–P90</span>
      <span className="inline-flex items-center gap-1.5"><span className="size-[8px] rotate-45 rounded-[2px] border-2 border-ink-2 bg-white" /> Attuale</span>
      <span className="inline-flex items-center gap-1.5"><span className="h-3 w-[1.5px] bg-ink-3/60" /> Mediana di riferimento</span>
    </div>
  );
}

/** Dominio comune "rotondo" che include tutti i valori. */
export function niceDomain(values: number[], step = 5): [number, number] {
  const lo = Math.min(...values);
  const hi = Math.max(...values);
  return [Math.floor(lo / step) * step, Math.ceil(hi / step) * step];
}
