"use client";

import { useEffect, useRef, useState } from "react";
import { ApiError } from "./api";

export interface ApiState<T> {
  data: T | null;
  error: ApiError | null;
  /** true al primo caricamento (nessun dato da mostrare). */
  loading: boolean;
  /** true durante un ricaricamento con dati precedenti ancora visibili. */
  refreshing: boolean;
  reload: () => void;
}

/**
 * Esegue una chiamata API quando cambiano le dipendenze.
 * Durante il ricaricamento i dati precedenti restano visibili (la UI li attenua, senza salti di layout).
 */
export function useApi<T>(fn: (() => Promise<T>) | null, deps: unknown[]): ApiState<T> {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [pending, setPending] = useState(fn !== null);
  const [tick, setTick] = useState(0);
  const fnRef = useRef(fn);

  useEffect(() => {
    fnRef.current = fn;
  });

  useEffect(() => {
    const f = fnRef.current;
    if (!f) return;
    let alive = true;
    setPending(true);
    f()
      .then((d) => {
        if (!alive) return;
        setData(d);
        setError(null);
      })
      .catch((e: unknown) => {
        if (!alive) return;
        setError(e instanceof ApiError ? e : new ApiError(0, e instanceof Error ? e.message : "Errore inatteso"));
      })
      .finally(() => alive && setPending(false));
    return () => {
      alive = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, tick]);

  return {
    data,
    error,
    loading: pending && data === null,
    refreshing: pending && data !== null,
    reload: () => setTick((t) => t + 1),
  };
}
