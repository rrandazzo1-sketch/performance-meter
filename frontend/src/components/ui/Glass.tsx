"use client";

import { motion, type HTMLMotionProps } from "motion/react";
import clsx from "clsx";
import type { ReactNode } from "react";

export function GlassCard({ className, children, strong, ...rest }: HTMLMotionProps<"div"> & { strong?: boolean }) {
  return (
    <motion.div
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
      className={clsx(strong ? "glass-strong" : "glass", "rounded-3xl", className)}
      {...rest}
    >
      {children}
    </motion.div>
  );
}

export function SectionTitle({ eyebrow, title, action, description }: {
  eyebrow?: string;
  title: string;
  description?: ReactNode;
  action?: ReactNode;
}) {
  return (
    <div className="mb-4 flex items-end justify-between gap-4">
      <div>
        {eyebrow && <p className="mb-1 text-[11px] font-semibold uppercase tracking-[0.12em] text-ink-3">{eyebrow}</p>}
        <h2 className="text-[17px] font-semibold tracking-tight text-ink">{title}</h2>
        {description && <p className="mt-1 max-w-2xl text-[13px] leading-relaxed text-ink-2">{description}</p>}
      </div>
      {action}
    </div>
  );
}

export function PageHeader({ title, subtitle, actions }: { title: string; subtitle?: ReactNode; actions?: ReactNode }) {
  return (
    <div className="mb-8 flex flex-wrap items-end justify-between gap-4">
      <div>
        <h1 className="text-[30px] font-semibold leading-tight tracking-[-0.02em] text-ink">{title}</h1>
        {subtitle && <p className="mt-1.5 text-[14px] text-ink-2">{subtitle}</p>}
      </div>
      {actions && <div className="flex items-center gap-2">{actions}</div>}
    </div>
  );
}

export function Button({ variant = "secondary", className, ...rest }: React.ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary" | "ghost";
}) {
  return (
    <button
      className={clsx(
        "inline-flex h-9 shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-full px-4 text-[13px] font-medium transition-all active:scale-[0.98] disabled:pointer-events-none disabled:opacity-45",
        variant === "primary" && "bg-ink text-white shadow-[0_4px_14px_rgba(29,29,31,0.18)] hover:bg-[#2d2d30]",
        variant === "secondary" && "border border-white/80 bg-white/70 text-ink shadow-[0_2px_8px_rgba(31,38,135,0.05)] hover:bg-white",
        variant === "ghost" && "text-ink-2 hover:bg-white/60 hover:text-ink",
        className,
      )}
      {...rest}
    />
  );
}

export function Pill({ children, className }: { children: ReactNode; className?: string }) {
  return (
    <span className={clsx("inline-flex items-center gap-1 rounded-full border border-white/80 bg-white/60 px-2 py-0.5 text-[11px] font-medium text-ink-2", className)}>
      {children}
    </span>
  );
}
