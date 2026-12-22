"use client";

import { useCallback, useMemo, useRef, useState } from "react";
import { AnimatePresence, motion } from "motion/react";
import { Building2, CheckCircle2, Download, FileSpreadsheet, Loader2, MessageSquareHeart, Save, ShieldCheck, Trash2, UploadCloud, XCircle } from "lucide-react";
import clsx from "clsx";
import { useCompany } from "@/lib/company-context";
import { api, ApiError } from "@/lib/api";
import { useApi } from "@/lib/use-api";
import type { ImportReport, KpiConfig, SurveyResult } from "@/lib/types";
import { fmtDate, fmtNumber, PERSPECTIVE_LABEL, PERSPECTIVE_ORDER } from "@/lib/format";
import { Button, GlassCard, PageHeader, SectionTitle } from "@/components/ui/Glass";
import { CardSkeleton } from "@/components/ui/States";

const PERIOD_RE = /^\d{4}(-H[12]|-Q[1-4]|-(0[1-9]|1[0-2]))?$/;

const SAMPLE_CSV = `period,code,value,quality,source,note
2024,fin.revenue,10800000,,Bilancio 2024,
2024,fin.ebit,860000,,Bilancio 2024,
2024,fin.depreciation,320000,,Bilancio 2024,
2024,fin.equity,3100000,,Bilancio 2024,
2024,fin.inventory,950000,,Bilancio 2024,
2024,fin.trade_receivables,2500000,,Bilancio 2024,
2024,fin.trade_payables,1900000,,Bilancio 2024,
2024,fin.cogs,7200000,,Bilancio 2024,
2024,fin.digital_investment,150000,,Piano IT,
2024,SCRAP,6.5,MEASURED,MES,
2024,OEE,68,MEASURED,MES,
2025,crm_active_users,18,MEASURED,Log CRM,
2025,crm_registered_users,25,MEASURED,Log CRM,
2025,DATA_Q,72,ESTIMATED,Audit interno,stima del responsabile IT
`;

export function DataPage() {
  const { company } = useCompany();
  return (
    <div>
      <PageHeader title="Dati e configurazione" subtitle="Carica bilanci e metriche, registra le survey clienti, imposta target e soglie dei KPI." />
      <div className="grid items-start gap-5 xl:grid-cols-[minmax(0,1.25fr)_minmax(0,1fr)]">
        <div className="grid min-w-0 grid-cols-1 gap-5">
          {company && <ImportCard companyId={company.id} companyName={company.name} />}
          {company && <KpiConfigCard companyId={company.id} />}
        </div>
        <div className="grid min-w-0 grid-cols-1 gap-5">
          <NewCompanyCard />
          {company && <SurveyCard companyId={company.id} />}
          {company && <ImportHistory companyId={company.id} />}
        </div>
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ import */

function ImportCard({ companyId, companyName }: { companyId: number; companyName: string }) {
  const { bump } = useCompany();
  const [file, setFile] = useState<File | null>(null);
  const [drag, setDrag] = useState(false);
  const [dryRun, setDryRun] = useState(false);
  const [busy, setBusy] = useState(false);
  const [report, setReport] = useState<ImportReport | null>(null);
  const [error, setError] = useState<string | null>(null);
  const input = useRef<HTMLInputElement>(null);

  const pick = (f: File | undefined) => {
    if (!f) return;
    if (!/\.(csv|json|txt)$/i.test(f.name)) {
      setError("Formato non supportato: usa un file .csv o .json");
      return;
    }
    if (f.size > 10 * 1024 * 1024) {
      setError("File troppo grande (max 10 MB)");
      return;
    }
    setFile(f);
    setReport(null);
    setError(null);
  };

  const upload = async () => {
    if (!file) return;
    setBusy(true);
    setError(null);
    try {
      const r = await api.importFile(companyId, file, dryRun);
      setReport(r);
      if (!r.dryRun && r.rowsOk > 0) bump();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Errore inatteso");
    } finally {
      setBusy(false);
    }
  };

  const downloadSample = () => {
    const url = URL.createObjectURL(new Blob([SAMPLE_CSV], { type: "text/csv" }));
    const a = document.createElement("a");
    a.href = url;
    a.download = "performance-meter-esempio.csv";
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <GlassCard strong className="p-6">
      <SectionTitle eyebrow={`Import · ${companyName}`} title="Carica dati aziendali"
        description={<>Formato a righe: <code className="text-[12px]">period, code, value[, quality, source, note]</code>. <code className="text-[12px]">code</code> è un KPI (es. SCRAP), un componente grezzo (es. crm_active_users) o una voce di bilancio <code className="text-[12px]">fin.&lt;campo&gt;</code>. Periodi: 2024, 2025-H1, 2025-Q3, 2025-07. Accettati CSV con virgola o punto e virgola (decimali all&apos;italiana) e JSON.</>}
        action={<Button variant="ghost" onClick={downloadSample}><Download size={14} /> CSV di esempio</Button>} />

      <div
        onDragOver={(e) => { e.preventDefault(); setDrag(true); }}
        onDragLeave={() => setDrag(false)}
        onDrop={(e) => { e.preventDefault(); setDrag(false); pick(e.dataTransfer.files[0]); }}
        onClick={() => input.current?.click()}
        onKeyDown={(e) => (e.key === "Enter" || e.key === " ") && input.current?.click()}
        role="button" tabIndex={0} aria-label="Seleziona o trascina un file CSV o JSON"
        className={clsx("flex cursor-pointer flex-col items-center justify-center rounded-3xl border-[1.5px] border-dashed px-6 py-10 text-center transition-all",
          drag ? "scale-[1.01] border-accent bg-accent-soft/60" : "border-ink-3/30 bg-white/40 hover:border-accent/50 hover:bg-white/60")}
      >
        <input ref={input} type="file" accept=".csv,.json,.txt,text/csv,application/json" className="hidden"
          onChange={(e) => pick(e.target.files?.[0])} />
        <motion.div animate={drag ? { y: -4 } : { y: 0 }} className="mb-3 flex size-12 items-center justify-center rounded-2xl bg-white/80 text-accent shadow-[0_4px_14px_rgba(91,91,214,0.15)]">
          {file ? <FileSpreadsheet size={22} /> : <UploadCloud size={22} />}
        </motion.div>
        {file ? (
          <>
            <p className="text-[14px] font-semibold text-ink">{file.name}</p>
            <p className="text-[12px] text-ink-3">{fmtNumber(file.size / 1024, 1)} KB · clicca per cambiare file</p>
          </>
        ) : (
          <>
            <p className="text-[14px] font-semibold text-ink">Trascina qui il file</p>
            <p className="text-[12px] text-ink-3">oppure clicca per selezionarlo · CSV o JSON, max 10 MB</p>
          </>
        )}
      </div>

      <div className="mt-4 flex flex-wrap items-center gap-3">
        <label className="flex cursor-pointer items-center gap-2 text-[12.5px] text-ink-2">
          <input type="checkbox" checked={dryRun} onChange={(e) => setDryRun(e.target.checked)} className="size-4 accent-[#5b5bd6]" />
          <ShieldCheck size={14} className="text-accent" /> Solo verifica (non salva)
        </label>
        <Button variant="primary" className="ml-auto" disabled={!file || busy} onClick={() => void upload()}>
          {busy ? <Loader2 size={14} className="animate-spin" /> : <UploadCloud size={14} />}
          {dryRun ? "Verifica file" : "Importa"}
        </Button>
      </div>

      {error && <p className="mt-4 rounded-xl bg-[#dc3c3d]/8 px-3 py-2 text-[12.5px] text-critical-ink" role="alert">{error}</p>}
      <AnimatePresence>{report && <ImportReportView r={report} />}</AnimatePresence>
    </GlassCard>
  );
}

function ImportReportView({ r }: { r: ImportReport }) {
  const ok = r.status === "COMPLETED";
  return (
    <motion.div initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: "auto" }} exit={{ opacity: 0, height: 0 }} className="overflow-hidden">
      <div className={clsx("mt-4 rounded-2xl p-4", ok ? "bg-[#0aac23]/8" : r.rowsOk > 0 ? "bg-[#fbb315]/10" : "bg-[#dc3c3d]/8")} role="status">
        <p className="flex items-center gap-2 text-[13.5px] font-semibold text-ink">
          {ok ? <CheckCircle2 size={16} className="text-good" /> : <XCircle size={16} className={r.rowsOk > 0 ? "text-warning" : "text-critical"} />}
          {r.dryRun ? "Verifica completata" : ok ? "Import completato" : r.rowsOk > 0 ? "Import parziale" : "Import non riuscito"}
          <span className="font-normal text-ink-2">— {r.rowsOk} righe valide su {r.rowsTotal}{r.rowsError > 0 && `, ${r.rowsError} con errori`}</span>
        </p>
        {!r.dryRun && r.rowsOk > 0 && <p className="mt-1 text-[12px] text-ink-2">Scorecard, previsioni e raccomandazioni sono già aggiornate.</p>}
        {r.errors.length > 0 && (
          <div className="mt-3 max-h-56 overflow-auto rounded-xl bg-white/70">
            <table className="w-full text-[12px]">
              <thead className="sticky top-0 bg-white/95"><tr className="text-left text-ink-3"><th className="px-3 py-1.5 font-medium">Riga</th><th className="px-3 py-1.5 font-medium">Problema</th></tr></thead>
              <tbody>
                {r.errors.map((e) => (
                  <tr key={`${e.row}-${e.message}`} className="border-t border-hairline">
                    <td className="px-3 py-1.5 tabular-nums text-ink-2">{e.row}</td>
                    <td className="px-3 py-1.5 text-ink">{e.message}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </motion.div>
  );
}

/* ------------------------------------------------------------------ nuova azienda */

function NewCompanyCard() {
  const { refresh } = useCompany();
  const templates = useApi(() => api.templates(), []);
  const [name, setName] = useState("");
  const [sector, setSector] = useState("");
  const [template, setTemplate] = useState("generic-manufacturing");
  const [growth, setGrowth] = useState("3");
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    const g = Number(growth.replace(",", "."));
    if (!name.trim()) return setMsg({ ok: false, text: "Inserisci il nome dell'azienda" });
    if (!Number.isFinite(g) || g < -30 || g > 30) return setMsg({ ok: false, text: "Crescita di mercato tra −30% e +30%" });
    setBusy(true);
    setMsg(null);
    try {
      const c = await api.createCompany({ name: name.trim(), sector: sector.trim() || undefined, templateCode: template, marketGrowth: g / 100 });
      await refresh(c.id);
      setName("");
      setSector("");
      setMsg({ ok: true, text: `${c.name} creata e selezionata: ora carica i suoi dati.` });
    } catch (err) {
      setMsg({ ok: false, text: err instanceof ApiError ? [err.message, ...err.details].join(" · ") : "Errore inatteso" });
    } finally {
      setBusy(false);
    }
  };

  const selected = templates.data?.find((t) => t.code === template);
  return (
    <GlassCard className="scroll-mt-6 p-6" id="nuova-azienda">
      <SectionTitle eyebrow="Multi-azienda" title="Nuova azienda" description="Il template imposta KPI attivi, target e soglie di partenza; potrai modificarli in qualsiasi momento." />
      <form onSubmit={(e) => void submit(e)} className="grid gap-3">
        <Field label="Ragione sociale"><input value={name} onChange={(e) => setName(e.target.value)} maxLength={200} className={inputCls} placeholder="Es. Rossi Packaging S.p.A." /></Field>
        <Field label="Settore (opzionale)"><input value={sector} onChange={(e) => setSector(e.target.value)} maxLength={200} className={inputCls} placeholder="Es. Packaging flessibile" /></Field>
        <div className="grid grid-cols-[1fr_120px] gap-3">
          <Field label="Template KPI">
            <select value={template} onChange={(e) => setTemplate(e.target.value)} className={inputCls}>
              {(templates.data ?? []).map((t) => <option key={t.code} value={t.code}>{t.name}</option>)}
            </select>
          </Field>
          <Field label="Crescita mercato %"><input value={growth} onChange={(e) => setGrowth(e.target.value)} inputMode="decimal" className={clsx(inputCls, "tabular-nums")} /></Field>
        </div>
        {selected && <p className="text-[11.5px] leading-relaxed text-ink-3">{selected.description} · {selected.kpiCount} KPI</p>}
        <div className="flex items-center gap-3">
          <Button variant="primary" type="submit" disabled={busy}>{busy ? <Loader2 size={14} className="animate-spin" /> : <Building2 size={14} />} Crea azienda</Button>
          {msg && <p className={clsx("text-[12px]", msg.ok ? "text-good-ink" : "text-critical-ink")} role="status">{msg.text}</p>}
        </div>
      </form>
    </GlassCard>
  );
}

/* ------------------------------------------------------------------ survey */

function SurveyCard({ companyId }: { companyId: number }) {
  const { bump } = useCompany();
  const [period, setPeriod] = useState(String(new Date().getFullYear()));
  const [type, setType] = useState<"NPS_0_10" | "LIKERT_1_5">("NPS_0_10");
  const [raw, setRaw] = useState("");
  const [busy, setBusy] = useState(false);
  const [res, setRes] = useState<SurveyResult | null>(null);
  const [err, setErr] = useState<string | null>(null);

  const parsed = useMemo(() => raw.split(/[\s;,]+/).map((s) => s.trim().replace(",", ".")).filter(Boolean).map(Number), [raw]);
  const invalid = parsed.filter((n) => !Number.isFinite(n) || (type === "NPS_0_10" ? n < 0 || n > 10 : n < 1 || n > 5)).length;

  const submit = async () => {
    if (!PERIOD_RE.test(period)) return setErr("Periodo non valido (es. 2025 o 2025-H2)");
    if (parsed.length === 0 || invalid > 0) return setErr(invalid ? `${invalid} risposte fuori scala` : "Inserisci le risposte");
    setBusy(true);
    setErr(null);
    try {
      setRes(await api.survey(companyId, { period, type, responses: parsed }));
      bump();
    } catch (e) {
      setErr(e instanceof ApiError ? e.message : "Errore inatteso");
    } finally {
      setBusy(false);
    }
  };

  return (
    <GlassCard className="p-6">
      <SectionTitle eyebrow="Voce del cliente" title="Survey clienti"
        description="Incolla i punteggi delle risposte: NPS standard (0–10) oppure scala Likert 1–5 (CSAT e NPS proxy, come nella tesi)." />
      <div className="grid grid-cols-[110px_1fr] gap-3">
        <Field label="Periodo"><input value={period} onChange={(e) => setPeriod(e.target.value)} className={clsx(inputCls, "tabular-nums")} /></Field>
        <Field label="Scala">
          <select value={type} onChange={(e) => setType(e.target.value as typeof type)} className={inputCls}>
            <option value="NPS_0_10">NPS 0–10 (“Ci raccomanderebbe?”)</option>
            <option value="LIKERT_1_5">Likert 1–5 (soddisfazione)</option>
          </select>
        </Field>
      </div>
      <Field label={`Risposte${parsed.length ? ` · ${parsed.length} lette${invalid ? `, ${invalid} non valide` : ""}` : ""}`}>
        <textarea value={raw} onChange={(e) => setRaw(e.target.value)} rows={3} className={clsx(inputCls, "h-auto py-2 font-mono text-[12px]")}
          placeholder={type === "NPS_0_10" ? "10 9 8 10 6 9 7 10…" : "5 4 5 4 5 3…"} />
      </Field>
      <div className="mt-3 flex items-center gap-3">
        <Button variant="primary" onClick={() => void submit()} disabled={busy}>{busy ? <Loader2 size={14} className="animate-spin" /> : <MessageSquareHeart size={14} />} Calcola e registra</Button>
        {err && <p className="text-[12px] text-critical-ink" role="alert">{err}</p>}
      </div>
      {res && (
        <div className="mt-4 grid grid-cols-3 gap-2 text-center">
          <Mini label={res.npsIsProxy ? "NPS (proxy)" : "NPS"} value={res.nps === null ? "—" : fmtNumber(res.nps, 1)} />
          <Mini label="CSAT" value={res.csat === null ? "—" : `${fmtNumber(res.csat, 2)}/5`} />
          <Mini label="Risposte" value={String(res.responses)} />
        </div>
      )}
    </GlassCard>
  );
}

/* ------------------------------------------------------------------ configurazione KPI */

function KpiConfigCard({ companyId }: { companyId: number }) {
  const { version, bump } = useCompany();
  const cfg = useApi(() => api.kpiConfig(companyId), [companyId, version]);
  const [edits, setEdits] = useState<Record<string, Partial<KpiConfig>>>({});
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null);
  const [resetKey, setResetKey] = useState(0);
  const dirty = Object.keys(edits).length;

  const edit = useCallback((code: string, patch: Partial<KpiConfig>) =>
    setEdits((e) => ({ ...e, [code]: { ...e[code], ...patch } })), []);

  const save = async () => {
    setBusy(true);
    setMsg(null);
    try {
      await api.updateKpiConfig(companyId, Object.entries(edits).map(([kpiCode, p]) => ({ kpiCode, ...p })));
      setEdits({});
      setResetKey((k) => k + 1);
      bump();
      setMsg({ ok: true, text: "Configurazione salvata: scorecard ricalcolata." });
    } catch (e) {
      setMsg({ ok: false, text: e instanceof ApiError ? [e.message, ...e.details].join(" · ") : "Errore inatteso" });
    } finally {
      setBusy(false);
    }
  };

  if (!cfg.data) return <CardSkeleton lines={8} />;
  return (
    <GlassCard className="p-6">
      <SectionTitle eyebrow="Configurazione" title="Target e soglie dei KPI"
        description="Soglie semaforiche come quota del target: verde ≥ soglia verde, giallo ≥ soglia gialla, altrimenti rosso (default della tesi: 90% / 75%)."
        action={<div className="flex items-center gap-2">
          {dirty > 0 && <Button variant="ghost" onClick={() => { setEdits({}); setResetKey((k) => k + 1); }}><Trash2 size={14} /> Annulla</Button>}
          <Button variant="primary" disabled={!dirty || busy} onClick={() => void save()}>
            {busy ? <Loader2 size={14} className="animate-spin" /> : <Save size={14} />} Salva{dirty ? ` (${dirty})` : ""}
          </Button>
        </div>} />
      {msg && <p className={clsx("mb-3 text-[12px]", msg.ok ? "text-good-ink" : "text-critical-ink")} role="status">{msg.text}</p>}
      <div className="max-h-[560px] overflow-auto rounded-2xl bg-white/50">
        <table className="w-full text-[12.5px]">
          <thead className="sticky top-0 z-10 bg-white/95 backdrop-blur">
            <tr className="text-left text-[11px] text-ink-3">
              <th className="px-3 py-2 font-medium">Attivo</th>
              <th className="px-2 py-2 font-medium">KPI</th>
              <th className="px-2 py-2 text-right font-medium">Target</th>
              <th className="px-2 py-2 text-right font-medium">Verde ≥</th>
              <th className="px-2 py-2 text-right font-medium">Giallo ≥</th>
              <th className="px-2 py-2 font-medium">Owner</th>
            </tr>
          </thead>
          {PERSPECTIVE_ORDER.map((p) => (
            <tbody key={`${p}-${resetKey}`}>
              <tr><td colSpan={6} className="bg-black/[0.025] px-3 py-1.5 text-[10.5px] font-semibold uppercase tracking-[0.1em] text-ink-3">{PERSPECTIVE_LABEL[p]}</td></tr>
              {cfg.data!.filter((k) => k.perspective === p).map((k) => {
                const e = { ...k, ...edits[k.kpiCode] };
                return (
                  <tr key={k.kpiCode} className={clsx("border-t border-hairline", edits[k.kpiCode] && "bg-accent-soft/40", !e.active && "opacity-55")}>
                    <td className="px-3 py-1.5"><input type="checkbox" checked={e.active} onChange={(ev) => edit(k.kpiCode, { active: ev.target.checked })} className="size-4 accent-[#5b5bd6]" aria-label={`Attiva ${k.name}`} /></td>
                    <td className="px-2 py-1.5"><span className="block max-w-[220px] truncate text-ink" title={k.name}>{k.name}</span><span className="text-[10.5px] text-ink-3">{k.kpiCode} · {k.unit} · {k.direction === "LOWER" ? "↓ meglio" : "↑ meglio"}</span></td>
                    <td className="px-2 py-1.5 text-right"><NumCell value={e.target} onChange={(v) => edit(k.kpiCode, { target: v })} label={`Target ${k.name}`} /></td>
                    <td className="px-2 py-1.5 text-right"><NumCell value={e.greenFrom * 100} pct onChange={(v) => v !== null && edit(k.kpiCode, { greenFrom: v / 100 })} label={`Soglia verde ${k.name}`} /></td>
                    <td className="px-2 py-1.5 text-right"><NumCell value={e.yellowFrom * 100} pct onChange={(v) => v !== null && edit(k.kpiCode, { yellowFrom: v / 100 })} label={`Soglia gialla ${k.name}`} /></td>
                    <td className="px-2 py-1.5"><input defaultValue={k.owner ?? ""} onBlur={(ev) => ev.target.value !== (k.owner ?? "") && edit(k.kpiCode, { owner: ev.target.value })} className="h-7 w-28 rounded-lg border border-transparent bg-transparent px-1.5 text-[12px] hover:border-hairline focus:border-accent/40 focus:bg-white" aria-label={`Owner ${k.name}`} /></td>
                  </tr>
                );
              })}
            </tbody>
          ))}
        </table>
      </div>
    </GlassCard>
  );
}

function NumCell({ value, onChange, pct, label }: { value: number | null; onChange: (v: number | null) => void; pct?: boolean; label: string }) {
  const [text, setText] = useState(value === null ? "" : fmtNumber(value, 2));
  return (
    <span className="inline-flex items-center gap-0.5">
      <input value={text} aria-label={label} inputMode="decimal"
        onChange={(e) => setText(e.target.value)}
        onBlur={() => {
          const t = text.trim();
          if (t === "") return onChange(null);
          const n = Number(t.includes(",") ? t.replace(/\./g, "").replace(",", ".") : t);
          if (Number.isFinite(n)) onChange(n);
          else setText(value === null ? "" : fmtNumber(value, 2));
        }}
        className="h-7 w-[72px] rounded-lg border border-transparent bg-transparent px-1.5 text-right text-[12px] tabular-nums hover:border-hairline focus:border-accent/40 focus:bg-white" />
      {pct && <span className="text-[11px] text-ink-3">%</span>}
    </span>
  );
}

/* ------------------------------------------------------------------ storico */

function ImportHistory({ companyId }: { companyId: number }) {
  const { version } = useCompany();
  const h = useApi(() => api.imports(companyId), [companyId, version]);
  if (!h.data || h.data.length === 0) return null;
  return (
    <GlassCard className="p-6">
      <SectionTitle eyebrow="Audit" title="Import recenti" />
      <ul className="space-y-1.5">
        {h.data.slice(0, 8).map((i) => (
          <li key={i.id} className="flex items-center gap-3 rounded-xl bg-white/55 px-3 py-2 text-[12px]">
            {i.status === "COMPLETED" ? <CheckCircle2 size={14} className="text-good" /> : <XCircle size={14} className={i.status === "PARTIAL" ? "text-warning" : "text-critical"} />}
            <span className="min-w-0 flex-1 truncate text-ink">{i.filename}</span>
            <span className="tabular-nums text-ink-2">{i.rowsOk}/{i.rowsTotal}</span>
            <span className="text-ink-3">{fmtDate(i.createdAt)}</span>
          </li>
        ))}
      </ul>
    </GlassCard>
  );
}

/* ------------------------------------------------------------------ util */

const inputCls = "h-9 w-full rounded-xl border border-white/80 bg-white/70 px-3 text-[13px] text-ink shadow-[inset_0_1px_2px_rgba(0,0,0,0.03)] outline-none transition focus:border-accent/40 focus:bg-white focus:ring-4 focus:ring-accent/10";

function Field({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <label className="grid gap-1">
      <span className="text-[11.5px] font-medium text-ink-2">{label}</span>
      {children}
    </label>
  );
}

function Mini({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-xl bg-white/65 px-2.5 py-2">
      <p className="text-[10.5px] text-ink-3">{label}</p>
      <p className="text-[16px] font-semibold tabular-nums text-ink">{value}</p>
    </div>
  );
}
