"use client";

import { motion } from "motion/react";
import type { DriverContribution } from "@/lib/types";
import { fmtPp } from "@/lib/format";

/**
 * Contributi dei driver (Shapley) come barre divergenti attorno allo zero:
 * blu = spinge in su, rosso = spinge in giù. Il segno è anche nel testo (+/−), non solo nel colore.
 */
export function DriverBars({ drivers, max, limit = 6 }: { drivers: DriverContribution[]; max?: number; limit?: number }) {
  const shown = drivers.filter((d) => Math.abs(d.contributionPp) >= 0.005).slice(0, limit);
  if (shown.length === 0) {
    return <p className="text-[12px] text-ink-3">Nessun driver con effetto apprezzabile.</p>;
  }
  const m = max ?? Math.max(...shown.map((d) => Math.abs(d.contributionPp)), 0.1);
  return (
    <ul className="space-y-1.5">
      {shown.map((d, i) => {
        const w = (Math.abs(d.contributionPp) / m) * 50;
        const pos = d.contributionPp >= 0;
        return (
          <li key={d.group} className="grid grid-cols-[minmax(0,1fr)_minmax(0,1.1fr)_64px] items-center gap-3 rounded-lg px-1 py-0.5 hover:bg-white/50"
            title={`${d.label}: ${fmtPp(d.contributionPp)}`}>
            <span className="truncate text-[12px] text-ink-2">{d.label}</span>
            <div className="relative h-[10px]">
              <div className="absolute inset-y-[-3px] left-1/2 w-px bg-ink-3/40" />
              <motion.div
                className="absolute top-0 h-[10px]"
                style={{
                  background: pos ? "var(--color-pos)" : "var(--color-neg)",
                  borderRadius: pos ? "0 4px 4px 0" : "4px 0 0 4px",
                  left: pos ? "50%" : undefined,
                  right: pos ? undefined : "50%",
                }}
                initial={{ width: 0 }}
                animate={{ width: `${w}%` }}
                transition={{ duration: 0.5, delay: i * 0.04, ease: [0.22, 1, 0.36, 1] }}
              />
            </div>
            <span className="text-right text-[12px] font-medium tabular-nums text-ink">{fmtPp(d.contributionPp)}</span>
          </li>
        );
      })}
    </ul>
  );
}
