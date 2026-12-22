"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { motion } from "motion/react";
import { LayoutDashboard, Lightbulb, SlidersHorizontal, UploadCloud } from "lucide-react";
import clsx from "clsx";

const LINKS = [
  { href: "/", label: "Panoramica", icon: LayoutDashboard },
  { href: "/simulatore", label: "Simulatore What-If", icon: SlidersHorizontal },
  { href: "/insights", label: "Insights e azioni", icon: Lightbulb },
  { href: "/dati", label: "Dati e configurazione", icon: UploadCloud },
];

export function NavLinks({ compact }: { compact?: boolean }) {
  const path = usePathname();
  if (compact) {
    return (
      <nav className="flex gap-1">
        {LINKS.map(({ href, label, icon: Icon }) => (
          <Link key={href} href={href} aria-label={label}
            className={clsx("flex size-9 items-center justify-center rounded-xl", path === href ? "bg-white text-ink shadow-sm" : "text-ink-2")}>
            <Icon size={17} />
          </Link>
        ))}
      </nav>
    );
  }
  return (
    <nav className="mt-4 flex flex-col gap-0.5">
      {LINKS.map(({ href, label, icon: Icon }) => {
        const active = path === href;
        return (
          <Link key={href} href={href}
            className={clsx("relative flex items-center gap-3 rounded-xl px-3 py-2.5 text-[13.5px] font-medium transition-colors",
              active ? "text-ink" : "text-ink-2 hover:text-ink")}>
            {active && (
              <motion.span layoutId="nav-active" className="absolute inset-0 rounded-xl bg-white/85 shadow-[0_2px_10px_rgba(31,38,135,0.07)]"
                transition={{ type: "spring", stiffness: 420, damping: 34 }} />
            )}
            <Icon size={17} className={clsx("relative", active ? "text-accent" : "")} strokeWidth={2} />
            <span className="relative">{label}</span>
          </Link>
        );
      })}
    </nav>
  );
}

export function NavLinksFallback() {
  return (
    <nav className="mt-4 flex flex-col gap-0.5">
      {LINKS.map(({ href, label, icon: Icon }) => (
        <Link key={href} href={href} className="flex items-center gap-3 rounded-xl px-3 py-2.5 text-[13.5px] font-medium text-ink-2">
          <Icon size={17} /> {label}
        </Link>
      ))}
    </nav>
  );
}
