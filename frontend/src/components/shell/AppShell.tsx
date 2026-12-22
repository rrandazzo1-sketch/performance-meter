import { Suspense, type ReactNode } from "react";
import { Gauge } from "lucide-react";
import { CompanyProvider } from "@/lib/company-context";
import { NavLinks, NavLinksFallback } from "./NavLinks";
import { CompanySwitcher } from "./CompanySwitcher";

export function AppShell({ children }: { children: ReactNode }) {
  return (
    <CompanyProvider>
      <div className="mx-auto flex min-h-screen max-w-[1500px] gap-6 px-4 py-4 lg:px-6">
        <aside className="glass sticky top-4 hidden h-[calc(100vh-2rem)] w-[248px] shrink-0 flex-col rounded-[28px] p-4 lg:flex">
          <div className="mb-6 flex items-center gap-2.5 px-2 pt-1">
            <div className="flex size-9 items-center justify-center rounded-xl bg-gradient-to-br from-[#e9e4fb] via-[#e3f1f6] to-[#f8e6ee] shadow-[inset_0_1px_0_rgba(255,255,255,0.9)]">
              <Gauge size={18} className="text-accent" strokeWidth={2.2} />
            </div>
            <div className="leading-tight">
              <p className="text-[14px] font-semibold tracking-tight text-ink">Performance Meter</p>
              <p className="text-[11px] text-ink-3">Digital Balanced Scorecard</p>
            </div>
          </div>
          <CompanySwitcher />
          <Suspense fallback={<NavLinksFallback />}>
            <NavLinks />
          </Suspense>
          <div className="mt-auto px-2 text-[10.5px] leading-relaxed text-ink-3">
            Metodo: Randazzo, <i>Measuring digital performance</i> — Digital BSC, 4 prospettive.
          </div>
        </aside>
        <div className="min-w-0 flex-1">
          <div className="glass mb-4 flex items-center justify-between rounded-2xl px-4 py-2.5 lg:hidden">
            <div className="flex items-center gap-2">
              <Gauge size={18} className="text-accent" />
              <span className="text-[14px] font-semibold">Performance Meter</span>
            </div>
            <Suspense fallback={null}>
              <NavLinks compact />
            </Suspense>
          </div>
          <div className="lg:hidden">
            <CompanySwitcher />
          </div>
          <main className="pb-16 pt-2 lg:pt-6">{children}</main>
        </div>
      </div>
    </CompanyProvider>
  );
}
