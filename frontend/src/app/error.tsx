"use client";

import { useEffect } from "react";
import { ErrorState } from "@/components/ui/States";

export default function ErrorPage({ error, retry }: { error: unknown; retry: () => void }) {
  useEffect(() => {
    console.error(error);
  }, [error]);
  const message = error instanceof Error ? error.message : "Errore inatteso nell'interfaccia.";
  return <ErrorState message={message} onRetry={retry} />;
}
