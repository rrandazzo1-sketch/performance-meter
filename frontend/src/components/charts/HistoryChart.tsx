"use client";

import { CartesianGrid, Line, LineChart, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import type { KpiHistory } from "@/lib/types";
import { fmtKpi, fmtNumber, fmtPeriod, QUALITY_LABEL } from "@/lib/format";

interface Row {
  period: string;
  label: string;
  value: number;
  quality: string;
}

/** Serie storica di un KPI: una serie (slot 1), target come linea di riferimento, crosshair + tooltip. */
export function HistoryChart({ history }: { history: KpiHistory }) {
  const rows: Row[] = history.points
    .filter((p) => p.value !== null)
    .map((p) => ({ period: p.period, label: fmtPeriod(p.period), value: p.value as number, quality: p.quality ? QUALITY_LABEL[p.quality] : "" }));

  const values = rows.map((r) => r.value).concat(history.target !== null ? [history.target] : []);
  const lo = Math.min(...values);
  const hi = Math.max(...values);
  const pad = (hi - lo || Math.abs(hi) || 1) * 0.18;

  return (
    <div className="h-[220px] w-full">
      <ResponsiveContainer width="100%" height="100%">
        <LineChart data={rows} margin={{ top: 16, right: 56, bottom: 4, left: 4 }}>
          <CartesianGrid vertical={false} stroke="var(--color-grid)" strokeWidth={1} />
          <XAxis dataKey="label" tickLine={false} axisLine={{ stroke: "var(--color-axis)" }}
            tick={{ fill: "var(--color-ink-3)", fontSize: 11 }} interval="preserveStartEnd" />
          <YAxis domain={[lo - pad, hi + pad]} tickLine={false} axisLine={false} width={48}
            tick={{ fill: "var(--color-ink-3)", fontSize: 11, fontVariantNumeric: "tabular-nums" } as never}
            tickFormatter={(v: number) => fmtNumber(v, Math.abs(v) >= 100 ? 0 : 1)} />
          {history.target !== null && (
            <ReferenceLine y={history.target} stroke="var(--color-ink-3)" strokeWidth={1}
              label={{ value: `Target ${fmtKpi(history.target, history.unit)}`, position: "right", fill: "var(--color-ink-2)", fontSize: 10.5 }} />
          )}
          <Tooltip
            cursor={{ stroke: "var(--color-ink-3)", strokeWidth: 1 }}
            content={({ active, payload }) => {
              if (!active || !payload?.length) return null;
              const r = payload[0].payload as Row;
              return (
                <div className="glass-strong rounded-xl px-3 py-2 text-[12px]">
                  <p className="text-[13px] font-semibold tabular-nums text-ink">{fmtKpi(r.value, history.unit)}</p>
                  <p className="flex items-center gap-1.5 text-ink-2">
                    <span className="inline-block h-[2px] w-3 rounded-full bg-series-1" />
                    {r.label}{r.quality ? ` · ${r.quality}` : ""}
                  </p>
                </div>
              );
            }}
          />
          <Line type="monotone" dataKey="value" stroke="var(--color-series-1)" strokeWidth={2}
            dot={{ r: 4, fill: "var(--color-series-1)", stroke: "#fff", strokeWidth: 2 }}
            activeDot={{ r: 5.5, fill: "var(--color-series-1)", stroke: "#fff", strokeWidth: 2 }}
            isAnimationActive animationDuration={600} />
        </LineChart>
      </ResponsiveContainer>
    </div>
  );
}
