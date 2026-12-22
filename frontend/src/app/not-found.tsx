import Link from "next/link";
import { Compass } from "lucide-react";
import { EmptyState } from "@/components/ui/States";

export default function NotFound() {
  return (
    <EmptyState title="Pagina non trovata" icon={<Compass size={22} />}
      action={<Link href="/" className="inline-flex h-9 items-center rounded-full bg-ink px-4 text-[13px] font-medium text-white">Torna alla panoramica</Link>}>
      L&apos;indirizzo richiesto non esiste.
    </EmptyState>
  );
}
