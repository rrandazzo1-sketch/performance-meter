"use client";

import { animate, motion, useMotionValue, useTransform } from "motion/react";
import { useEffect } from "react";

/** Punteggio 0–100 come arco (stat tile con indicatore): il numero è il dato principale. */
export function ScoreGauge({ score, size = 168, label = "su 100" }: { score: number | null; size?: number; label?: string }) {
  const stroke = 12;
  const r = (size - stroke) / 2;
  const c = 2 * Math.PI * r;
  const arc = 0.75; // 270°
  const value = useMotionValue(0);
  const dash = useTransform(value, (v) => `${(v / 100) * c * arc} ${c}`);
  const text = useTransform(value, (v) => (score === null ? "—" : Math.round(v).toString()));

  useEffect(() => {
    const controls = animate(value, score ?? 0, { duration: 1.1, ease: [0.22, 1, 0.36, 1] });
    return () => controls.stop();
  }, [score, value]);

  return (
    <div className="relative" style={{ width: size, height: size }}>
      <svg width={size} height={size} className="-rotate-[225deg]" aria-hidden>
        <defs>
          <linearGradient id="pm-gauge" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#7c8cf0" />
            <stop offset="100%" stopColor="#257de0" />
          </linearGradient>
        </defs>
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="rgba(29,29,31,0.07)" strokeWidth={stroke}
          strokeDasharray={`${c * arc} ${c}`} strokeLinecap="round" />
        <motion.circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="url(#pm-gauge)" strokeWidth={stroke}
          strokeLinecap="round" style={{ strokeDasharray: dash }} />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <motion.span className="text-[44px] font-semibold leading-none tracking-[-0.03em] text-ink tabular-nums" aria-label={`Punteggio ${score ?? "non disponibile"}`}>
          {text}
        </motion.span>
        <span className="mt-1 text-[11.5px] text-ink-3">{label}</span>
      </div>
    </div>
  );
}
