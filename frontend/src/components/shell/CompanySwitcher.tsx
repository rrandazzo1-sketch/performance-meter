"use client";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { AnimatePresence, motion } from "motion/react";
import { Building2, Check, ChevronsUpDown, Plus } from "lucide-react";
import clsx from "clsx";
import { useCompany } from "@/lib/company-context";
import { Skeleton } from "@/components/ui/States";

export function CompanySwitcher() {
  const { companies, company, loading, select } = useCompany();
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const onDown = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    document.addEventListener("mousedown", onDown);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onDown);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  if (loading) return <Skeleton className="mb-2 h-[52px] rounded-2xl" />;

  return (
    <div ref={ref} className="relative mb-2">
      <button
        onClick={() => setOpen((o) => !o)}
        aria-haspopup="listbox"
        aria-expanded={open}
        className="flex w-full items-center gap-2.5 rounded-2xl border border-white/80 bg-white/65 px-3 py-2.5 text-left shadow-[0_2px_10px_rgba(31,38,135,0.05)] transition hover:bg-white/85"
      >
        <div className="flex size-8 shrink-0 items-center justify-center rounded-lg bg-accent-soft text-accent">
          <Building2 size={16} />
        </div>
        <div className="min-w-0 flex-1">
          <p className="truncate text-[13px] font-semibold text-ink">{company?.name ?? "Nessuna azienda"}</p>
          <p className="truncate text-[11px] text-ink-3">{company?.sector ?? "Crea o seleziona un'azienda"}</p>
        </div>
        <ChevronsUpDown size={15} className="shrink-0 text-ink-3" />
      </button>
      <AnimatePresence>
        {open && (
          <motion.div
            initial={{ opacity: 0, y: -4, scale: 0.98 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: -4, scale: 0.98 }}
            transition={{ duration: 0.16 }}
            className="glass-strong absolute left-0 right-0 top-[calc(100%+6px)] z-30 rounded-2xl p-1.5"
            role="listbox"
          >
            {companies.map((c) => (
              <button key={c.id} role="option" aria-selected={c.id === company?.id}
                onClick={() => { select(c.id); setOpen(false); }}
                className={clsx("flex w-full items-center gap-2 rounded-xl px-2.5 py-2 text-left text-[13px] hover:bg-black/[0.04]",
                  c.id === company?.id ? "font-semibold text-ink" : "text-ink-2")}>
                <span className="min-w-0 flex-1 truncate">{c.name}</span>
                {c.demo && <span className="rounded-md bg-accent-soft px-1.5 text-[10px] font-semibold text-accent">DEMO</span>}
                {c.id === company?.id && <Check size={14} className="text-accent" strokeWidth={2.6} />}
              </button>
            ))}
            <div className="my-1 h-px bg-hairline" />
            <Link href="/dati#nuova-azienda" onClick={() => setOpen(false)}
              className="flex items-center gap-2 rounded-xl px-2.5 py-2 text-[13px] font-medium text-accent hover:bg-accent-soft/60">
              <Plus size={15} /> Nuova azienda
            </Link>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
