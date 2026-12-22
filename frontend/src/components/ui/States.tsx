"use client";

import { AlertTriangle, Inbox, RotateCw } from "lucide-react";
import clsx from "clsx";
import type { ReactNode } from "react";
import { Button, GlassCard } from "./Glass";

export function Skeleton({ className }: { className?: string }) {
  return <div className={clsx("skeleton", className)} aria-hidden />;
}

/** Skeleton in vetro con la stessa geometria della card finale (niente salti di layout). */
export function CardSkeleton({ className, lines = 3 }: { className?: string; lines?: number }) {
  return (
    <div className={clsx("glass rounded-3xl p-6", className)} aria-busy="true" aria-label="Caricamento">
      <Skeleton className="mb-4 h-3 w-24" />
      <Skeleton className="mb-6 h-8 w-32" />
      {Array.from({ length: lines }).map((_, i) => (
        <Skeleton key={i} className="mb-2.5 h-3" />
      ))}
    </div>
  );
}

export function ErrorState({ message, details, onRetry }: { message: string; details?: string[]; onRetry?: () => void }) {
  return (
    <GlassCard className="flex items-start gap-4 p-6" role="alert">
      <div className="flex size-10 shrink-0 items-center justify-center rounded-2xl bg-[#dc3c3d]/10">
        <AlertTriangle className="text-critical" size={20} />
      </div>
      <div className="min-w-0 flex-1">
        <p className="text-[14px] font-semibold text-ink">Qualcosa non ha funzionato</p>
        <p className="mt-1 text-[13px] text-ink-2">{message}</p>
        {details && details.length > 0 && (
          <ul className="mt-2 list-disc pl-5 text-[12px] text-ink-2">
            {details.map((d) => <li key={d}>{d}</li>)}
          </ul>
        )}
      </div>
      {onRetry && (
        <Button onClick={onRetry}>
          <RotateCw size={14} /> Riprova
        </Button>
      )}
    </GlassCard>
  );
}

export function EmptyState({ title, children, action, icon }: { title: string; children?: ReactNode; action?: ReactNode; icon?: ReactNode }) {
  return (
    <GlassCard className="flex flex-col items-center px-8 py-14 text-center">
      <div className="mb-4 flex size-12 items-center justify-center rounded-2xl bg-accent-soft text-accent">
        {icon ?? <Inbox size={22} />}
      </div>
      <p className="text-[16px] font-semibold text-ink">{title}</p>
      {children && <div className="mt-2 max-w-md text-[13px] leading-relaxed text-ink-2">{children}</div>}
      {action && <div className="mt-5">{action}</div>}
    </GlassCard>
  );
}
