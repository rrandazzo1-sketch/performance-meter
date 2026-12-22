"use client";

import { motion } from "motion/react";
import { ChevronRight, Coins, Cog, GraduationCap, Users } from "lucide-react";
import type { KpiResult, Perspective, PerspectiveScore } from "@/lib/types";
import { fmtKpi, fmtNumber, fmtPeriod } from "@/lib/format";
import { AchievementBar } from "@/components/charts/AchievementBar";
import { QualityTag, StatusBadge } from "@/components/ui/Status";

const ICON: Record<Perspective, typeof Coins> = {
  FINANCIAL: Coins,
  CUSTOMER: Users,
  INTERNAL_PROCESS: Cog,
  LEARNING_GROWTH: GraduationCap,
};

const CAUSAL: Record<Perspective, string> = {
  LEARNING_GROWTH: "Fondamenta: abilita i processi",
  INTERNAL_PROCESS: "Efficienza: genera valore per il cliente",
  CUSTOMER: "Mercato: trasforma il valore in ricavi",
  FINANCIAL: "Risultato: esito della catena causale",
};

export function PerspectiveCard({ p, onSelect, index }: { p: PerspectiveScore; onSelect: (k: KpiResult) => void; index: number }) {
  const Icon = ICON[p.perspective];
  return (
    <motion.section
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.5, delay: 0.08 * index, ease: [0.22, 1, 0.36, 1] }}
      className="glass rounded-3xl p-5"
      aria-label={`Prospettiva ${p.label}`}
    >
      <header className="mb-4 flex items-start justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="flex size-10 items-center justify-center rounded-2xl bg-white/80 text-accent shadow-[inset_0_1px_0_rgba(255,255,255,1),0_2px_8px_rgba(31,38,135,0.06)]">
            <Icon size={19} strokeWidth={2} />
          </div>
          <div>
            <h3 className="text-[15px] font-semibold tracking-tight text-ink">{p.label}</h3>
            <p className="text-[11.5px] text-ink-3">{CAUSAL[p.perspective]} · peso {fmtNumber(p.weight * 100, 0)}%</p>
          </div>
        </div>
        <div className="text-right">
          <p className="text-[26px] font-semibold leading-none tracking-[-0.02em] text-ink tabular-nums">{p.score === null ? "—" : fmtNumber(p.score, 0)}</p>
          <p className="mt-1 text-[10.5px] text-ink-3">punteggio</p>
        </div>
      </header>
      <ul className="-mx-2">
        {p.kpis.map((k) => (
          <li key={k.code}>
            <button onClick={() => onSelect(k)}
              className="group grid w-full grid-cols-[minmax(0,1fr)_auto_auto] items-center gap-x-4 rounded-xl px-2 py-2 text-left transition-colors hover:bg-white/70">
              <span className="min-w-0">
                <span className="flex min-w-0 items-center gap-1.5">
                  <span className="truncate text-[13px] font-medium text-ink" title={k.name}>{k.name}</span>
                  <QualityTag quality={k.quality === "REPORTED" ? null : k.quality} />
                </span>
                <span className="block truncate text-[11px] text-ink-3">
                  {k.target !== null ? `target ${k.direction === "LOWER" ? "≤" : "≥"} ${fmtKpi(k.target, k.unit)}` : "senza target"}
                  {k.period && ` · ${fmtPeriod(k.period)}`}
                </span>
              </span>
              <span className="flex w-[148px] flex-col items-end gap-1">
                <span className="text-[14px] font-semibold leading-none tabular-nums text-ink">{fmtKpi(k.value, k.unit)}</span>
                <AchievementBar achievement={k.achievement} status={k.status} width={88} />
              </span>
              <span className="flex w-[96px] items-center justify-end gap-1">
                <StatusBadge status={k.status} compact />
                <ChevronRight size={13} className="text-ink-3 opacity-0 transition-opacity group-hover:opacity-100" />
              </span>
            </button>
          </li>
        ))}
      </ul>
    </motion.section>
  );
}
