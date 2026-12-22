#!/usr/bin/env node
/**
 * Test end-to-end dell'intera catena: frontend (proxy Next) → backend Java → motore KPI → ONNX → raccomandazioni.
 * Crea un'azienda temporanea, carica dati reali in CSV formato italiano, verifica i numeri e la cancella.
 *
 *   node scripts/e2e-smoke.mjs                       # stack locale (frontend :3000, backend :8080)
 *   PM_E2E_BASE=http://host:3000/api/pm node scripts/e2e-smoke.mjs
 *
 * Nessuna dipendenza: usa fetch/FormData di Node ≥ 18. Exit code 1 al primo controllo fallito.
 */

const BASE = process.env.PM_E2E_BASE ?? "http://localhost:3000/api/pm";
const BACKEND = process.env.PM_E2E_BACKEND ?? "http://localhost:8080/api/v1";
const VIEWER = process.env.PM_E2E_VIEWER ?? "viewer:viewer-dev";

// bilancio 2024 di una PMI fittizia, separatore ';' e numeri all'italiana (come un export di Excel)
const CSV = `period;code;value;quality;source;note
2024;fin.revenue;10.800.000;;Bilancio 2024;
2024;fin.ebit;860.000;;Bilancio 2024;
2024;fin.depreciation;320.000;;Bilancio 2024;
2024;fin.inventory;950.000;;Bilancio 2024;
2024;fin.trade_receivables;2.500.000;;Bilancio 2024;
2024;fin.trade_payables;1.900.000;;Bilancio 2024;
2024;fin.cogs;7.200.000;;Bilancio 2024;
2024;SCRAP;6,5;MEASURED;MES;
2024;OEE;68;MEASURED;MES;
2025;crm_active_users;18;MEASURED;Log CRM;
2025;crm_registered_users;25;MEASURED;Log CRM;
2025;DATA_Q;72;ESTIMATED;Audit interno;stima
2025;CODICE_INESISTENTE;1;;;riga errata voluta
`;

let passed = 0;
const t0 = Date.now();

function check(cond, label, detail = "") {
  if (!cond) {
    console.error(`  ✗ ${label}${detail ? ` — ${detail}` : ""}`);
    throw new Error(`Controllo fallito: ${label}`);
  }
  passed++;
  console.log(`  ✓ ${label}${detail ? `  (${detail})` : ""}`);
}

const near = (a, b, tol) => a != null && Math.abs(a - b) <= tol;

async function call(method, path, body, { base = BASE, auth, expect } = {}) {
  const headers = {};
  if (auth) headers.Authorization = `Basic ${Buffer.from(auth).toString("base64")}`;
  let payload = body;
  if (body && !(body instanceof FormData)) {
    headers["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }
  const res = await fetch(base + path, { method, headers, body: payload, signal: AbortSignal.timeout(20_000) });
  const text = await res.text();
  const data = text ? (() => { try { return JSON.parse(text); } catch { return text; } })() : null;
  if (expect !== undefined) {
    check(res.status === expect, `${method} ${path} → ${expect}`, res.status === expect ? "" : `ricevuto ${res.status}: ${text.slice(0, 200)}`);
  } else if (!res.ok) {
    throw new Error(`${method} ${path} → ${res.status}: ${text.slice(0, 300)}`);
  }
  return data;
}

function kpi(scorecard, code) {
  for (const p of scorecard.perspectives) {
    const k = p.kpis.find((x) => x.code === code);
    if (k) return k;
  }
  return undefined;
}

async function main() {
  console.log(`Performance Meter — test E2E su ${BASE}\n`);

  console.log("1. Disponibilità");
  const companies = await call("GET", "/companies");
  check(Array.isArray(companies), "elenco aziende raggiungibile via proxy", `${companies.length} aziende`);

  console.log("2. Sicurezza");
  await call("POST", "/companies", { name: "x", templateCode: "generic-manufacturing" }, { base: BACKEND, auth: VIEWER, expect: 403 });
  await call("GET", "/companies", undefined, { base: BACKEND, expect: 401 });
  await call("GET", "/companies/1/scorecard?asOf=2024-H3", undefined, { expect: 400 });

  console.log("3. Nuova azienda da template");
  const company = await call("POST", "/companies", {
    name: `E2E Test ${new Date().toISOString().slice(0, 19)}`, sector: "Metalmeccanica", templateCode: "generic-manufacturing", marketGrowth: 0.03,
  });
  check(company.id > 0 && company.templateCode === "generic-manufacturing", "azienda creata", `id ${company.id}`);
  const id = company.id;

  try {
    console.log("4. Import CSV (formato italiano)");
    const form = () => {
      const fd = new FormData();
      fd.append("file", new Blob([CSV], { type: "text/csv" }), "bilancio-2024.csv");
      return fd;
    };
    const dry = await call("POST", `/companies/${id}/imports?dryRun=true`, form());
    check(dry.dryRun && dry.rowsOk === 12 && dry.rowsError === 1, "dry-run: 12 righe valide, 1 errore", `${dry.rowsOk}/${dry.rowsTotal}`);
    const empty = await call("GET", `/companies/${id}/scorecard`, undefined, { expect: 400 });
    check(/Nessun dato/.test(empty?.detail ?? ""), "dry-run non salva nulla", empty?.detail);

    const rep = await call("POST", `/companies/${id}/imports`, form());
    check(rep.rowsOk === 12 && rep.rowsError === 1 && rep.errors[0].message.includes("CODICE_INESISTENTE"),
      "import reale con errore riga per riga", `riga ${rep.errors[0]?.row}: ${rep.errors[0]?.message}`);

    console.log("5. Survey clienti");
    await call("POST", `/companies/${id}/surveys`, { period: "2025", type: "NPS_0_10", responses: [10, 9, 9, 8, 7, 10, 6, 9, 3, 10] });

    console.log("6. Calcolo deterministico dei KPI");
    const sc24 = await call("GET", `/companies/${id}/scorecard?asOf=2024`);
    check(near(kpi(sc24, "ROS")?.value, 7.963, 0.01), "ROS = EBIT / ricavi", `${kpi(sc24, "ROS")?.value}%`);
    check(near(kpi(sc24, "EBITDA_M")?.value, 10.926, 0.01), "EBITDA margin = (EBIT + ammortamenti) / ricavi", `${kpi(sc24, "EBITDA_M")?.value}%`);
    // DIO 950k/7,2M×365 = 48,16 · DSO 2,5M/10,8M×365 = 84,49 · DPO 1,9M/7,2M×365 = 96,32
    check(near(kpi(sc24, "CCC")?.value, 36.33, 0.2), "CCC = DIO + DSO − DPO", `${kpi(sc24, "CCC")?.value} gg`);
    check(near(kpi(sc24, "SCRAP")?.value, 6.5, 1e-9), "scarti letti con virgola decimale", `${kpi(sc24, "SCRAP")?.value}%`);

    const sc = await call("GET", `/companies/${id}/scorecard`);
    check(near(kpi(sc, "NPS")?.value, 40, 1e-9), "NPS dalla survey (5 promotori, 2 detrattori su 10)", `${kpi(sc, "NPS")?.value}`);
    check(near(kpi(sc, "CRM_ADOPT")?.value, 72, 1e-9), "CRM adoption da componenti grezzi 18/25", `${kpi(sc, "CRM_ADOPT")?.value}%`);
    check(sc.overallScore != null && sc.overallScore >= 0 && sc.overallScore <= 100, "indice di performance calcolato", `${sc.overallScore}/100, copertura ${sc.dataCoverage}%`);
    const hist = await call("GET", `/companies/${id}/kpis/ROS/history`);
    check(hist.points?.some((p) => p.period === "2024"), "storico KPI disponibile", `${hist.points?.length} punti`);

    console.log("7. Inferenza ML (ONNX) con spiegabilità");
    const fc = await call("GET", `/companies/${id}/forecast`);
    check(fc.targets.length === 3, "3 previsioni a 12 mesi", fc.targets.map((t) => `${t.label}: ${t.predictedPct}%`).join(" · "));
    for (const t of fc.targets) {
      check(t.p10Pct <= t.predictedPct && t.predictedPct <= t.p90Pct, `intervallo P10–P90 coerente (${t.target})`, `[${t.p10Pct}; ${t.p90Pct}]`);
      const sum = t.drivers.reduce((s, d) => s + d.contributionPp, 0);
      check(near(t.referencePct + sum, t.predictedPct, 0.05), `Shapley: riferimento + contributi = previsione (${t.target})`);
    }

    console.log("8. Simulatore What-If");
    const wi = await call("POST", `/companies/${id}/what-if`, { changes: { CRM_ADOPT: 95, SYS_INT: 85, SCRAP: 3 }, propagate: true });
    check(wi.targets.every((t) => t.deltaPp >= -1e-6), "più digitale e meno scarti non peggiorano nessun esito (monotonia)",
      wi.targets.map((t) => `${t.target} ${t.deltaPp >= 0 ? "+" : ""}${t.deltaPp} pp`).join(" · "));
    check(wi.computeMicros < 500_000, "ricalcolo sotto 0,5 s", `${(wi.computeMicros / 1000).toFixed(1)} ms`);
    const worse = await call("POST", `/companies/${id}/what-if`, { changes: { SCRAP: 15 }, propagate: false });
    check(worse.targets.find((t) => t.target === "ebitda_margin_next").deltaPp <= 1e-6, "più scarti non migliorano il margine");

    console.log("9. Raccomandazioni");
    const recs = (await call("GET", `/companies/${id}/recommendations?limit=20`)).items;
    check(recs.length > 0, "piano d'azione generato", `${recs.length} azioni; prima: "${recs[0].title}"`);
    check(recs.every((r, i) => i === 0 || recs[i - 1].priority >= r.priority), "azioni ordinate per priorità");
    check(recs.some((r) => r.severity === "DATA_GAP" || /misur/i.test(r.title)), "segnala i KPI senza dato da misurare");
  } finally {
    console.log("10. Pulizia");
    await call("DELETE", `/companies/${id}`, undefined, { expect: 204 });
    await call("GET", `/companies/${id}`, undefined, { expect: 404 });
  }

  console.log(`\nOK — ${passed} controlli superati in ${((Date.now() - t0) / 1000).toFixed(1)} s`);
}

main().catch((e) => {
  console.error(`\nFALLITO — ${e.message}`);
  process.exit(1);
});
