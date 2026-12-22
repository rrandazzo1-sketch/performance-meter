"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { api, ApiError } from "./api";
import type { Company } from "./types";

interface CompanyState {
  companies: Company[];
  company: Company | null;
  loading: boolean;
  error: string | null;
  /** Incrementato dopo import/modifiche: le viste lo usano come dipendenza per ricaricare. */
  version: number;
  select: (id: number) => void;
  refresh: (selectId?: number) => Promise<void>;
  bump: () => void;
}

const Ctx = createContext<CompanyState | null>(null);
const STORAGE_KEY = "pm.companyId";

export function CompanyProvider({ children }: { children: ReactNode }) {
  const [companies, setCompanies] = useState<Company[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [version, setVersion] = useState(0);

  const refresh = useCallback(async (selectId?: number) => {
    setError(null);
    try {
      const list = await api.companies();
      setCompanies(list);
      const stored = Number(window.localStorage.getItem(STORAGE_KEY));
      const wanted = selectId ?? (list.some((c) => c.id === stored) ? stored : list[0]?.id ?? null);
      setSelectedId(wanted ?? null);
      if (wanted) window.localStorage.setItem(STORAGE_KEY, String(wanted));
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Errore inatteso");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    // primo caricamento: lettura da localStorage + fetch (sincronizzazione con sistema esterno)
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void refresh();
  }, [refresh]);

  const select = useCallback((id: number) => {
    setSelectedId(id);
    window.localStorage.setItem(STORAGE_KEY, String(id));
  }, []);

  const bump = useCallback(() => setVersion((v) => v + 1), []);

  const value = useMemo<CompanyState>(() => ({
    companies,
    company: companies.find((c) => c.id === selectedId) ?? null,
    loading,
    error,
    version,
    select,
    refresh,
    bump,
  }), [companies, selectedId, loading, error, version, select, refresh, bump]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useCompany(): CompanyState {
  const v = useContext(Ctx);
  if (!v) throw new Error("useCompany fuori da CompanyProvider");
  return v;
}
