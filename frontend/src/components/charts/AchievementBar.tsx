import type { Status } from "@/lib/types";
import { fmtAchievement } from "@/lib/format";

const FILL: Record<Status, string> = {
  GREEN: "var(--color-good)",
  YELLOW: "var(--color-warning)",
  RED: "var(--color-critical)",
  NO_DATA: "var(--color-neutral)",
  NO_TARGET: "var(--color-neutral)",
};

/** Achievement verso il target: scala 0–150%, tacca al 100% (target). Il colore di stato è sempre affiancato dal badge. */
export function AchievementBar({ achievement, status, width = 96 }: { achievement: number | null; status: Status; width?: number }) {
  const max = 1.5;
  const a = achievement === null ? 0 : Math.max(0, Math.min(max, achievement));
  const pct = (a / max) * 100;
  const target = (1 / max) * 100;
  return (
    <div className="flex items-center gap-1.5" title={`Raggiungimento del target: ${fmtAchievement(achievement)}`}>
      <div className="relative h-[6px] rounded-full bg-black/[0.06]" style={{ width }}>
        {achievement !== null && (
          <div className="absolute inset-y-0 left-0 rounded-full" style={{ width: `${pct}%`, background: FILL[status] }} />
        )}
        <div className="absolute -top-[3px] h-[12px] w-[1.5px] rounded-full bg-ink/45" style={{ left: `${target}%` }} aria-hidden />
      </div>
      <span className="w-9 text-right text-[11px] tabular-nums text-ink-2">{fmtAchievement(achievement)}</span>
    </div>
  );
}
