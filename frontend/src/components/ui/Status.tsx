import { CircleAlert, CircleCheck, CircleDashed, CircleMinus, OctagonAlert, TrendingDown, TrendingUp, MoveRight } from "lucide-react";
import clsx from "clsx";
import type { DataQuality, Status, Trend } from "@/lib/types";
import { QUALITY_LABEL, STATUS_LABEL } from "@/lib/format";

/** Stato semaforico: colore riservato + icona + etichetta (mai solo colore). */
const STATUS_STYLE: Record<Status, { icon: typeof CircleCheck; dot: string; ink: string; bg: string }> = {
  GREEN: { icon: CircleCheck, dot: "text-good", ink: "text-good-ink", bg: "bg-[#0aac23]/10" },
  YELLOW: { icon: CircleAlert, dot: "text-warning", ink: "text-warning-ink", bg: "bg-[#fbb315]/14" },
  RED: { icon: OctagonAlert, dot: "text-critical", ink: "text-critical-ink", bg: "bg-[#dc3c3d]/10" },
  NO_DATA: { icon: CircleDashed, dot: "text-nodata", ink: "text-ink-3", bg: "bg-black/[0.04]" },
  NO_TARGET: { icon: CircleMinus, dot: "text-nodata", ink: "text-ink-3", bg: "bg-black/[0.04]" },
};

export function StatusBadge({ status, compact }: { status: Status; compact?: boolean }) {
  const s = STATUS_STYLE[status];
  const Icon = s.icon;
  return (
    <span className={clsx("inline-flex items-center gap-1 whitespace-nowrap rounded-full font-medium", s.bg, s.ink,
      compact ? "px-1.5 py-0.5 text-[10.5px]" : "px-2 py-0.5 text-[11.5px]")}>
      <Icon className={clsx("shrink-0", s.dot)} size={compact ? 12 : 13} strokeWidth={2.4} aria-hidden />
      {STATUS_LABEL[status]}
    </span>
  );
}

export function StatusIcon({ status, size = 16 }: { status: Status; size?: number }) {
  const s = STATUS_STYLE[status];
  const Icon = s.icon;
  return <Icon className={s.dot} size={size} strokeWidth={2.4} aria-label={STATUS_LABEL[status]} />;
}

export function TrendMark({ trend }: { trend: Trend | null }) {
  if (!trend) return null;
  const map = {
    IMPROVING: { Icon: TrendingUp, label: "In miglioramento", cls: "text-good-ink" },
    WORSENING: { Icon: TrendingDown, label: "In peggioramento", cls: "text-critical-ink" },
    STABLE: { Icon: MoveRight, label: "Stabile", cls: "text-ink-3" },
  } as const;
  const { Icon, label, cls } = map[trend];
  return (
    <span className={clsx("inline-flex items-center gap-1 text-[11px] font-medium", cls)} title={label}>
      <Icon size={13} strokeWidth={2.2} aria-hidden />
      {label}
    </span>
  );
}

export function QualityTag({ quality }: { quality: DataQuality | null }) {
  if (!quality || quality === "MEASURED") return null;
  const weak = quality === "ESTIMATED" || quality === "PROSPECTIVE" || quality === "IMPUTED";
  return (
    <span className={clsx("inline-flex items-center rounded-md px-1.5 py-px text-[10.5px] font-medium",
      weak ? "border border-dashed border-ink-3/50 text-ink-2" : "bg-black/[0.04] text-ink-2")}>
      {QUALITY_LABEL[quality]}
    </span>
  );
}
