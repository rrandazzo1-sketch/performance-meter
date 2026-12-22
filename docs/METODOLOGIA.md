# Performance Meter — metodologia, KPI e architettura

> Applicazione B2B **generale e multi-azienda** per misurare, spiegare e prevedere le performance aziendali.
> La metodologia deriva dalla tesi magistrale di Riccardo Randazzo (LUMSA, A.A. 2024-25):
> *"Measuring Digital Performance in the Self-Adhesive Label Industry"*, caso di studio su un converter italiano di etichette autoadesive (qui reso anonimo come *Etichette Demo S.r.l.*).
> Fonte di verità: la tesi (non inclusa nel repository). Questo documento ne riporta KPI, formule, target e riferimenti a sezioni, tabelle e figure.

## 0. Principi di progetto

- La tesi è la fonte di verità per **formule, KPI, target, soglie, catena causale**. Non inventare metriche generiche dove la tesi è specifica.
- La tesi è un **caso singolo**. L'app è **generale**: l'azienda del caso di studio = tenant demo anonimo + template di settore `label-converter`. Tutto ciò che è specifico (target, soglie, KPI attivi) è **configurazione per azienda**, mai hard-coded.
- Ciò che la tesi NON definisce (pesi di aggregazione, modello ML, regole di raccomandazione) è una **scelta di design dell'app**: va marcato come tale nel codice e nella UI ("default dell'app", non "dato della tesi").
- Ogni KPI ha: codice, prospettiva, formula, unità, direzione (↑ meglio / ↓ meglio), tipo (leading/lagging), frequenza, owner, fonte dati, `data_quality` (misurato | stimato | prospettico).
- Numeri KPI sempre `tabular-nums`. Lingua UI: italiano (i18n pronto per EN).

---

## 1. Sintesi metodologica della tesi

**Problema.** I PMS tradizionali (ROI, ROS, EBITDA) sono *lagging* e retrospettivi: non catturano la trasformazione digitale, i cui benefici arrivano con **18–36 mesi di ritardo** (Frederico 2020; Wolniak & Grebski 2024). Serve un sistema che integri indicatori finanziari e digitali/non finanziari *leading*.

**Framework.** **Digital Balanced Scorecard** (Kaplan & Norton 1992/1996, esteso con Wolniak & Grebski 2024, Kotarba 2017, Frederico 2020, Shin 2018, Szóka 2018). Conserva le **4 prospettive classiche** (nessuna quinta prospettiva "digitale"), arricchite da variabili digitali trasversali: *digital readiness, data maturity, digital customer experience*.

**Catena causale (strategy map)** — direzione di causalità usata da simulatore e modello predittivo:

```
Learning & Growth (input)  →  Internal Processes (trasformazione)  →  Customer (output)  →  Financial (outcome)
competenze, adozione tool,     lead time, scrap, workflow digitale,     NPS, retention, conv.,     ROI, ROS, EBITDA,
data quality, formazione       integrazione sistemi, OEE                digital revenue, CLV       crescita, CCC
```
Esempio della tesi: formazione digitale → competenze → uso efficace di Power BI/CRM → visibilità su inefficienze → ottimizzazione processi e relazione cliente → stabilità ricavi e margini → target finanziari.

**Design metodologico.** Single-case interventionist (Yin 2018; Jönsson & Lukka 2006), mixed methods, triangolazione (fonti, metodi, investigatori, teorie). Fasi: diagnosi → co-design (workshop) → test & refinement.

**Orientamento temporale ibrido** (contributo chiave): prospettive con storico (finanziaria, processi) = **retrospettive/diagnostiche**; prospettive senza dati (cliente/e-commerce) = **prospettiche**, con target da benchmark (FINAT RADAR 2024, Shopify B2B 2024). → Nell'app ogni KPI ha `mode: retrospective | prospective`.

**Linee guida per le PMI (sez. 2.4.6)** — vincoli di prodotto:
- pochi KPI strategici (la tesi parte da 45 candidati → **30 finali**: 6 F / 8 C / 8 P / 8 L&G, 80% non finanziari);
- frequenze calibrate: **giornaliera** (operativi di linea), **settimanale** (produzione-vendite), **mensile** (review direzione);
- KPI comprensibili, implementazione **incrementale**;
- **indici compositi solo nella prospettiva L&G**: processi e cliente restano disaggregati (feedback dei manager: se un indice cala bisogna sapere *quale* componente);
- **soglie semaforiche specifiche per KPI** (vedi §2.6);
- dashboard **one-page** per prospettive, semafori, trend 12 mesi, **spider chart** vs target;
- **owner per KPI** e review mensile (i primi 15 minuti del meeting direzione).

---

## 2. KPI, formule, target

### 2.1 Formule finanziarie (sez. 3.3.1, 2.2, 4.5)

| Codice | KPI | Formula | Note |
|---|---|---|---|
| `ROI` | Return on Investment | `EBIT / (Patrimonio netto + Debito netto) × 100` | capitale operativo investito approssimato |
| `ROS` | Return on Sales | `EBIT / Ricavi × 100` | |
| `EBITDA` | EBITDA | `Ricavi − Costi operativi (escl. D&A)` = `EBIT + D&A` | |
| `EBITDA_M` | EBITDA margin | `EBITDA / Ricavi vendite × 100` | ⚠ nella tesi il denominatore è **ricavi delle vendite**, non valore della produzione (verificato sui numeri) |
| `REV_G` | Crescita ricavi YoY | `(Ricavi_t / Ricavi_{t−1} − 1) × 100` | ricavi = valore della produzione |
| `DIO` | Days Inventory Outstanding | `Rimanenze / COGS × 365` | COGS ≈ materie prime + servizi + godimento beni di terzi |
| `DSO` | Days Sales Outstanding | `Crediti commerciali / Ricavi × 365` | |
| `DPO` | Days Payables Outstanding | `Debiti fornitori / COGS × 365` | |
| `CCC` | Cash Conversion Cycle | `DIO + DSO − DPO` | |
| `DIG_ROI` | ROI investimenti digitali | `(Beneficio economico attribuito − Investimento digitale cumulato) / Investimento digitale cumulato × 100` | la tesi definisce il concetto e il target (≥15%), non la regola di attribuzione → scelta app, configurabile |
| `DIG_REV` | Quota ricavi digitali | `Ricavi canali digitali / Ricavi totali × 100` | |
| `DIG_PAYBACK` | Payback investimenti digitali | anni per cui cash flow cumulato ≥ investimento | sez. 2.4.1 |

**Estensioni citate nella tesi (sez. 2.2), da offrire come KPI opzionali:** ROE, ROA (`Reddito operativo / Totale attivo`), ROIC (`NOPAT / (CCN operativo + Immobilizzazioni nette)`), Gross Margin, Operating Margin (`EBIT/Ricavi`), Operating Cash Flow, Free Cash Flow (`OCF − CAPEX`), Asset Turnover (`Ricavi / Totale attivo`).

**DuPont** (sez. 2.2.5), usato per la scomposizione esplicativa:
`ROE = (Utile netto / Ricavi) × (Ricavi / Totale attivo) × (Totale attivo / Patrimonio netto)`
Mapping digitale → leve DuPont (tesi): automazione → *asset turnover*; CRM/e-commerce → *profit margin* (pricing power); supply chain digitale → capitale circolante e rotazione.

### 2.2 KPI cliente

| Codice | KPI | Formula / definizione |
|---|---|---|
| `NPS` | Net Promoter Score | standard: `%promotori(9-10) − %detrattori(0-6)` su scala 0-10. **Proxy della tesi** se esiste solo Likert 1-5: `media × 2` (→ "~93"). L'app calcola NPS vero quando ha dati 0-10, altrimenti la proxy marcata `stimato` |
| `CSAT` | Customer satisfaction | media Likert 1-5 (27 item, 6 aree tematiche, sez. 3.3.3) |
| `RETENTION` | Retention rate | `clienti attivi in t e in t−1 / clienti attivi in t−1 × 100` |
| `DIG_REV` | Digital revenue % | vedi sopra |
| `ECOM_CONV` | Conversion e-commerce | `ordini / visitatori × 100` (lead-to-order) |
| `DIG_CLV` | Digital Customer Lifetime Value | valore atteso dei flussi del cliente pesato per probabilità di retention. Default app: `margine medio annuo × r / (1 + d − r)` |
| `CAC` | Customer Acquisition Cost | `costi marketing/vendita digitali / nuovi clienti digitali` |
| `REPEAT` | Repeat purchase rate | `clienti con ≥2 ordini online / clienti online × 100` |
| (extra) | Portal adoption rate, share of wallet, engagement rate, cart abandonment, % transazioni senza supporto umano, digital effort | sez. 2.3.2–2.3.4 |

### 2.3 KPI processi interni

| Codice | KPI | Formula / definizione |
|---|---|---|
| `ARTWORK_LT` | Artwork-to-print lead time | giorni tra approvazione artwork e avvio produzione (caso di studio: 15 gg, di cui 1 di approvazione cliente) |
| `SCRAP` | Scrap rate | `materiale scartato / materiale prodotto × 100` (segmentabile digitale vs tradizionale) |
| `DIG_WF` | % job end-to-end digitali | `job senza interruzioni manuali / job totali × 100`. ⚠ la tesi distingue "presenza di tool digitali" (~100%) da "E2E senza intervento manuale" (<30%): usare la seconda |
| `SYS_INT` | Systems integration index | `flussi dati automatici tra sistemi / flussi totali × 100` |
| `O2D` | Order-to-delivery | giorni ordine → consegna (scomponibile in elaborazione ordine, produzione, spedizione) |
| `OEE` | Overall Equipment Effectiveness | `Disponibilità × Performance × Qualità` (segmentabile per macchina digitale/tradizionale) |
| `SUST_MAT` | % materiali sostenibili | `valore materiali sostenibili / valore materie prime × 100` |
| `DIG_ORDER_PROC` | Tempo elaborazione ordine digitale | ore |
| (extra) | % etichette certificate riciclabili, on-time delivery (78% → 90% nelle conclusioni), setup/changeover time, first pass yield, line automation index, % macchine connesse a ERP/MES | sez. 2.3.3, 2.1.5 |

### 2.4 KPI Learning & Growth

| Codice | KPI | Formula / definizione |
|---|---|---|
| `BI_ADOPT` | Adozione Power BI/BI | `utenti attivi / utenti target × 100` |
| `CRM_ADOPT` | Adozione CRM | `utenti attivi mensili / utenti registrati × 100` (attivo = login + ≥1 operazione/mese) |
| `ECOM_PROF` | Competenza e-commerce | Likert 1-5 autovalutazione |
| `DIG_COMP` | Competenza digitale media | media delle 6 aree di competenza (Likert 1-5) |
| `DIG_TRAIN` | Ore di formazione digitale | `ore formazione digitale / dipendenti` (h/anno) |
| `DATA_Q` | Data quality | media di completezza, accuratezza, tempestività per sistema (ERP/MES/CRM) |
| `TOOL_SAT` | Soddisfazione strumenti | Likert 1-5 |
| `DIG_INNOV` | Iniziative di innovazione digitale | n/anno |
| (composito) | Digital Adoption Index | proposto dalla tesi solo per L&G: sintesi di BI, CRM, competenza e-commerce. I pesi non sono definiti → default app: media semplice normalizzata, configurabile |

### 2.5 BSC del caso di studio (Figura 8): baseline → target (template `label-converter`)

| Prospettiva | KPI: baseline → target |
|---|---|
| **Financial** (6) | ROI 10.8% → ≥12% · ROS 8.2% → ≥10% · EBITDA margin 16.4% → ≥18% · Revenue growth +2.4% → ≥8% · CCC 142 gg → ≤120 gg · Digital Inv. ROI N/A → ≥15% |
| **Customer** (8) | NPS ~93 → ≥85 · CSAT 4.66 → ≥4.7 · Retention TBD → ≥85% · Digital revenue 0% → 15-20% (entro 24 mesi) · E-com conversion 0% → 3-5% · Digital CLV N/A → €35k+ · CAC N/A → ≤€2,500 · Repeat purchase N/A → ≥60% |
| **Internal Processes** (8) | Artwork lead time 15 gg → ≤10 · Scrap 15% → ≤10% · Digital workflow <30% → ≥75% · Systems integration 50% → ≥80% · Order-to-delivery 18 gg → ≤14 · OEE TBD → ≥75% · Sustainable materials 50% → ≥70% · Digital order processing 24h → ≤2h |
| **Learning & Growth** (8) | Power BI adoption 30-35% → ≥70% · CRM adoption 50% → ≥85% · E-com proficiency 1.42 → ≥3.5 · Digital competency 2.98 → ≥3.8 · Digital training TBD → ≥16 h/anno · Data quality 70% → ≥85% · Tool satisfaction 4.42 → ≥4.5 · Digital innovation TBD → ≥3/anno |

### 2.6 Valutazione e semafori

- **Achievement** (formula dell'app, la tesi definisce solo le soglie): ↑ meglio `a = actual / target`; ↓ meglio `a = target / actual`; per target a intervallo (es. 15-20%) si usa l'estremo inferiore per il verde e si satura a 1 dentro l'intervallo. Achievement mostrato con cap a 1.5; nelle aggregazioni (punteggi di prospettiva e complessivo) cap a 1.0, così un KPI oltre target non compensa un KPI in rosso.
- **Soglie di default (prototipo della tesi):** 🟢 ≥ 90% del target · 🟡 75–90% · 🔴 < 75%. Arancione/giallo anche quando il **trend peggiora** pur restando vicino al target (sez. 2.4.7).
- **Override per KPI (decisione del workshop di gennaio 2026):** soglie calibrate su difficoltà e rilevanza strategica. Esempi della tesi: scrap 12% (da 15% verso 10%) merita riconoscimento → verde/giallo, non allarme; adozione CRM molto bassa → rosso immediato. La tesi non fornisce i valori numerici → l'app espone `green_from` e `yellow_from` per KPI, con default 0.90/0.75.
- **Aggregazione per prospettiva / score BSC complessivo:** **non definita dalla tesi**. Default app: media degli achievement (pesi uguali per KPI dentro la prospettiva, 25% per prospettiva). Pesi configurabili per azienda e mostrati in UI come assunzione.

### 2.7 Benchmark di settore citati (per template e dati sintetici)

- EBITDA margin: converter generalisti **10-15%**, nicchie premium **>20%**.
- Lag investimento digitale → effetto a bilancio: **18-36 mesi** (altrove 12-24).
- Italia, 150 converter: 62% ha almeno una linea digitale, **28%** integra i dati macchina col gestionale, **12%** allinea anche CRM e web-to-print.
- FINAT RADAR 2024: ~62% dei converter UE ha e-commerce almeno parziale. Mercato etichette UE > €17 mld, crescita > 5%/anno.
- CSAT dei converter premium: 4.3-4.7. NPS benchmark 30-50.
- DSO tipico 30-90 gg (più lungo per i key account).

### 2.8 Dati del caso di studio (seed del tenant demo)

Conto economico (k€): ricavi/valore della produzione · costi totali · patrimonio netto
`2020: 3834 · 3519 · 1064` | `2021: 4616 · 4296 · 1317` | `2022: 5340 · 5100 · 1396` | `2023: 5368 · 5041 · 1213` | `2024: 5539 · 5495 · 1482` | `H1 2025: 3405 · 2908 · 1627`
ROI: 2.5 · 0.2 · neg · neg · 12.44 · 10.73(H1). ROS %: 9.5 · 10.8 · 5.2 · 3.7 · 9.73 · 6.19(H1).
EBITDA k€ (margin %): 590 (15.99) · 559 (12.93) · 516 (10.45) · 544 (11.56) · 933 (16.89) · 453 (15.33, H1).
Sistemi per anno: Automation Engine (2020-21) → +CERM (2022) → bot di raccolta dati (2023) → Power BI + CRM MBO (2024-25).
Capitale circolante: 2022 rim. 486,520 · crediti 2,084,125 · debiti fornitori 2,748,781 · ricavi vendite 4,938,086 · COGS 3,689,571 → DIO 48, DSO 154, DPO 272, CCC −70 | 2023 → 43 / 163 / 311 / −105 | 2024 (rim. 530k, crediti 2,683k, debiti 3,088k, ricavi 5,523k, COGS 4,291k) → 45 / 177 / 262 / −40.
Investimenti digitali: e-commerce + integrazione ERP-CERM-web-to-print €120,832.40 (2024) + €58,712.50 (2025); Power BI €1,684.80/anno; CRM interno (costo non tracciato) → totale tracciabile ≈ €183k.
Clienti: 323 anagrafiche, 230 attivi (2024), 254 (2025 YTD), ricavo medio per cliente €24,076, top 10 = 68.6%, top 20 = 79.5% del fatturato.
Produzione 2024: 8,554 commesse (~713/mese), scrap ~15%, scarti e correzioni €28,026 + costo materiale −€120,654. Esempio di commessa: setup 20', stampa 13', totale ~41'.
Organizzazione: ~30 FTE. Survey interna: 12 risposte. Maturità digitale (fig. 5): frequenza d'uso 4.92, chiarezza strategia 3.17, digitalizzazione processi 3.75, accessibilità dati 3.33, integrazione 4.00, competenze 3.42, cultura 4.42, misurazione ROI 3.00. Uso strumenti (/6): GA4 5.92, e-commerce 5.58, CRM 5.50, CERM 4.75, Power BI 4.50. Competenze: automazione 3.92, gestionali 3.42, analisi dati 3.17, cybersecurity 2.67, digital marketing 2.25, e-commerce 1.42. Urgenza DBSC: 7.58/10.
Survey clienti: media 4.66 (mediana 4.75, sd 0.22, min 4.06, max 4.88). Per area: servizio 4.81, tecnica 4.78, tempi 4.66, prodotto 4.62, comunicazione 4.59, digitale 4.31. Campagna Meta: 70 visitatori, 3 ingaggiati (4.3%).
Data quality per sistema: ERP 75-80%, CERM 70-75%, CRM 60-70%.

### 2.9 Discrepanze trovate nella tesi (da risolvere prima del seed)

1. **Baseline della Fig. 8 ≠ tabelle del §4.5:** ROI 10.8 vs 12.44; ROS 8.2 vs 9.73; EBITDA margin 16.4 vs 16.89; crescita +2.4% vs +3.2% (5539/5368); **CCC 142 gg vs −40 gg** (tab. 6). Anche il target CCC ≤120 gg è incoerente con valori negativi.
2. **Crescita ricavi 2023:** il testo dice −0.5% e la tab. 2 −4.74%, ma i valori della tab. 1 danno **+0.5%** (5368 vs 5340). Nella tab. 2 la colonna "variazione dei costi" è in realtà il rapporto costi/valore della produzione (91.78% = 3519/3834).
3. **Target data quality:** ≥85% (§4.9 e Fig. 8) vs 90% (Conclusioni). **Target competenze:** ≥3.8 ovunque (ok).
4. **Base clienti:** 323 anagrafiche (§3.3.3) vs 360 (§3.3.5).
5. **Dipendenti:** ~30 FTE (§3.3) vs 35-40 (§4.1).
6. **Fig. 2:** i ricavi 2025 YTD sono identici a quelli 2024 (probabile copia); le righe 1-2 sono in k€ (1,442.4 e 739,40).
7. **DSO 2024:** il calcolo usa 2,685,000 ma il dato è 2,683,000 (impatto trascurabile).
8. **ROI H1 2025** non è annualizzato, quindi non va confrontato direttamente con i valori annuali.
9. **NPS "~93"** è una proxy (media Likert × 2 → 9.3/10), non un NPS standard.
10. **ROI incoerente con ROS ed EBIT:** ROI 2020 2.5% con ROS 9.5% implicherebbe un capitale investito ≈ 3.8× i ricavi; ROI 2022-23 "negativo" con ROS positivo. Il debito netto non è riportato, quindi il ROI non è ricalcolabile: nel seed è una metrica REPORTED (2020, 2021, 2024, 2025-H1), 2022-23 senza valore.

**Decisione per il seed:** si usano le tabelle del §4.5 (bilanci verificabili), non le baseline della Fig. 8. EBIT, ammortamenti e ricavi delle vendite 2020-21 e H1 2025 sono ricavati dai rapporti pubblicati (ROS, EBITDA, EBITDA margin su ricavi delle vendite).

---

## 3. Requisiti computazionali (motore di calcolo e ML)

**Cosa dice la tesi.** Il PMS maturo è anche *predittivo*, usa ML per pattern e anomalie (sez. 2.1.3). L'AI serve per analizzare effetti ritardati investimenti → risultati, relazioni non lineari ed effetti soglia, simulazione di scenari e **dati sintetici calibrati su benchmark** per la prospettiva cliente (sez. 3.1). Serve un modello di serie storiche che isoli l'effetto digitale dalle variabili esogene (sez. 1.3). **La tesi non specifica un algoritmo, iperparametri o pesi**: il modello è una scelta progettuale dell'app.

**Vincolo realistico.** Un'azienda fornisce circa 5 punti annuali (più eventuali dati mensili): troppo pochi per addestrare un modello per singola azienda. Strategia:
1. **Motore deterministico** (fonte primaria): calcolo KPI, achievement, semafori, DuPont, CCC. Puro, testabile, O(n KPI): microsecondi.
2. **Modello di panel** addestrato su un **dataset sintetico multi-azienda** (centinaia di aziende × 36-60 mesi) generato rispettando la catena causale L&G → P → C → F, i lag 12-36 mesi, i benchmark §2.7 e i range del caso di studio. Target: KPI finanziari a 12/24 mesi (ROS, EBITDA margin, crescita ricavi). Algoritmo proposto: gradient boosting (XGBoost/LightGBM) con feature laggate. Baseline di confronto: regressione ridge/ARDL. Validazione con split temporale e per azienda (GroupKFold); metriche MAE, RMSE, MAPE, R², più calibrazione degli intervalli (quantile regression o conformal).
3. **Explainability:** valori di Shapley **per gruppo di feature** (una per prospettiva o driver). Con ≤10 gruppi il calcolo esatto richiede 2^10 inferenze, quindi è fattibile in pochi ms con ONNX. Output: "il driver X contribuisce +Y pp a EBITDA margin previsto".
4. **Simulatore What-If:** l'utente sposta slider sui driver (es. adozione CRM 50 → 85%). Propagazione deterministica lungo la strategy map, poi inferenza ML, poi delta e contributi. Opzionale: Monte Carlo (~10k campioni) per bande di incertezza. Budget di latenza < 100 ms per risposta.
5. **Anomaly detection** sulle serie KPI (z-score robusto / Isolation Forest).
6. **Motore di raccomandazioni** (regole trasparenti, non LLM): KPI rosso/giallo → cause a monte nella strategy map → azioni tratte dalla tesi (roadmap a 3 fasi: 0-6 mesi infrastruttura e data quality, 6-18 mesi competenze e digitalizzazione workflow, 18-36 mesi ottimizzazione), con priorità = gap × importanza × posizione causale. "Quick win" organizzativi (data governance, formazione) prima dei nuovi investimenti tecnologici.
7. **Ri-addestramento:** man mano che i tenant caricano dati reali, si fa fine-tuning o ricalibrazione del modello di panel e si versiona il modello (model registry).

Pattern: **train in Python → export ONNX → serve nel runtime di produzione** (Java o C++, vedi architettura scelta).

---

## 4. Design System — "Mother-of-Pearl & Apple Glass"

- **Sfondo:** madreperla con gradiente mesh iridescente leggerissimo: `#F8F9FB` (bianco perla), `#F3EFFA` (lavanda), `#EBF5F8` (azzurro ghiaccio), `#FAF0F4` (rosa quarzo). Gradienti radiali sovrapposti, animazione lentissima (≥ 30 s) o statica se `prefers-reduced-motion`.
- **Superfici glass:** `bg-white/60 backdrop-blur-2xl border border-white/70 shadow-[0_8px_32px_rgba(31,38,135,0.06)]`, raggi 20-28 px (`rounded-3xl`). Gerarchia: page bg → glass panel → glass card → elementi interni `bg-white/40`.
- **Tipografia:** `Inter` (fallback `Plus Jakarta Sans`, system-ui). Scala: display 40/48 semibold, h1 28, h2 20, body 15, caption 12. **`tabular-nums` su tutti i numeri KPI**. Testo slate-900/700/500, mai nero puro.
- **Semafori (desaturati, eleganti):** verde `#34C759`-like attenuato, ambra `#FF9F0A` attenuato, rosso `#FF453A` attenuato, usati come dot, anelli o tinte di sfondo al 10-15%, mai a blocchi saturi.
- **Colori delle 4 prospettive (accenti pastello coerenti):** Financial = indaco tenue, Customer = rosa quarzo, Processes = azzurro ghiaccio, L&G = lavanda.
- **Grafici:** Recharts/Visx con linee sottili (1.5 px), griglie quasi invisibili, tooltip glass, spider/radar vs target, sparkline a 12 mesi, waterfall per Shapley e DuPont.
- **Motion:** Framer Motion con spring morbide (`stiffness 260, damping 30`), fade+scale 0.98→1 all'ingresso delle card, numeri con count-up, skeleton glass shimmer durante i caricamenti.
- **Icone:** Lucide, stroke 1.5.
- **Vietato:** dark neon, gradienti saturi, bordi pesanti, dashboard "gaming".
- **Accessibilità:** contrasto AA del testo sulle superfici glass (aggiungere un velo bianco se serve), focus ring visibili, semafori sempre accompagnati da icona o testo (mai solo colore).

---

## 5. Architettura (Opzione B, approvata)

Next.js (Fase 3) → REST/JSON → **Java 21 + Spring Boot 4.2** (motore KPI, scoring, DuPont, What-If, inferenza ONNX in-process, raccomandazioni) → PostgreSQL (H2 su file in sviluppo). **Python solo offline** per generare il panel sintetico e addestrare/esportare i modelli ONNX. Nessun C++: un'inferenza costa microsecondi, e un What-If completo con Shapley esatto (≤2^10 inferenze in batch) circa 10 ms.

```
performance-meter/
├─ docs/                 METODOLOGIA.md (la tesi resta fuori dal repository)
├─ ml/                   Python 3.12 (venv .venv)
│  ├─ causal_map.json    strategy map: 19 feature, 10 gruppi, 18 archi, 3 target (condivisa con il backend)
│  ├─ pm_ml/synth.py     panel sintetico multi-azienda (800 × 10 anni)
│  ├─ pm_ml/train.py     modelli MONOTONI (HGB vincolato vs lineare a segni vincolati), quantili P10/P90 + CQR, export ONNX, model_card.json
│  ├─ tests/             pytest
│  └─ models/            *.onnx + model_card.json + causal_map.json  ← letti dal backend (pm.ml.models-dir)
├─ frontend/             Next.js 16 (vedi sotto)
├─ launcher/             PerformanceMeter.cs (launcher WinForms, .NET Framework 4.x) + icona
├─ scripts/              dev.ps1 (avvio locale), build-exe.ps1 (pacchetto portabile), test-all.ps1 (tutte le verifiche), e2e-smoke.mjs (test end-to-end)
├─ docker-compose.yml    Postgres + backend + frontend (+ ml-train con --profile training)
└─ backend/              Maven (mvnw), com.performancemeter
   ├─ catalog/           KpiCatalog, TemplateRegistry, Playbook (+ resources/catalog/*.json)
   ├─ domain/ repository/  JPA: Company, FinancialStatement, MetricInput, KpiConfig, DataImport
   ├─ engine/            KpiEngine, ScoringEngine, DuPontEngine, SurveyCalculator, Period (puri, senza Spring data)
   ├─ ml/                OnnxModelService, ShapleyExplainer, StrategyMapPropagator
   ├─ service/           Company, Scorecard (+CompanyDataset as-of), Forecast (previsione/What-If/leve), Recommendation, Import
   ├─ api/               controller REST v1, DTO record validati (api/dto/Dtos.java), ProblemDetail (RFC 9457)
   ├─ config/            Security (HTTP Basic, ruoli VIEWER/ANALYST), CORS, OpenAPI, PmProperties
   └─ seed/DemoSeeder    tenant demo anonimo (§2.8)
```

**Schema DB** (Flyway `V1__init.sql`): `company` (pesi di prospettiva, crescita di mercato, flag demo) · `financial_statement` (company+period, voci di bilancio) · `metric_input` (company+period+code, valore, qualità MEASURED/REPORTED/ESTIMATED/PROSPECTIVE, fonte, nota) · `kpi_config` (attivo, target, target_max, soglie verde/giallo, peso, owner) · `data_import` (audit). I KPI **non sono salvati**: vengono ricalcolati a ogni richiesta dai dati grezzi (unica fonte di verità, nessuna cache da invalidare).

**Periodi:** `2024`, `2025-H1`, `2025-Q3`, `2025-07`. Lo scorecard usa, per ogni KPI, l'ultimo valore disponibile fino ad `asOf` (cadenze diverse per prospettiva). Il trend confronta periodi della stessa durata.

**Import:** formato lungo `period,code,value[,quality,source,note]`. `code` può essere un KPI, un componente grezzo (es. `crm_active_users`) o un campo di bilancio `fin.<campo>`. CSV con `,` oppure `;` (virgola decimale), BOM accettato; JSON `{rows:[...]}`; `dryRun`; errori riga per riga.

**API `/api/v1`** (Swagger: `/swagger-ui.html`): `companies` CRUD · `templates` · `kpi-definitions` · `companies/{id}/kpi-config` GET/PUT · `/imports` (multipart, `/imports/json`, storico) · `/surveys` · `/scorecard?asOf` · `/kpis/{code}/history` · `/dupont?period` · `/forecast?asOf` · `POST /what-if` · `/levers` · `/recommendations?limit` · `/model`.
Ruoli: VIEWER = GET + What-If; ANALYST = tutto. Utenti dev `admin/admin-dev`, `viewer/viewer-dev`, da sovrascrivere in produzione (`PM_ADMIN_USER`/`PM_ADMIN_PASSWORD`, `PM_VIEWER_USER`/`PM_VIEWER_PASSWORD`; vedi `.env.example`).

**ML:** target `ebitda_margin_next`, `ros_next`, `revenue_growth_next` (12 mesi). Intervallo = quantili P10/P90 ± offset conformale. Spiegazione = Shapley esatto per gruppi di driver rispetto al profilo mediano (previsione) o allo stato attuale (What-If). I driver mancanti vengono imputati con la mediana e segnalati.
**Vincoli di monotonia** (`GOOD_DIRECTION` / `TARGET_DIRECTION` in `train.py`): più competenze, adozione, qualità dati, integrazione, workflow digitale, OEE, CSAT, retention, quota digitale e investimento dell'anno prima non possono peggiorare gli esiti; più scarti, lead time e DSO non possono migliorarli; l'investimento dell'anno corrente pesa sul margine (J-curve). Senza vincoli il modello imparava correlazioni spurie fra leve (nel panel crescono insieme) e il What-If mostrava, per esempio, "più CRM → ROS più basso". Ogni target registra in `model_card.json` vincoli e violazioni misurate (0), e un test pytest lo verifica. Con i vincoli la selezione sceglie oggi il lineare a segni vincolati per tutti e tre i target (R² 0,88–0,95, MAE inferiore alla persistenza).
**Il modello è addestrato su dati sintetici**: va presentato come stima direzionale (disclaimer in ogni risposta).

**Raccomandazioni:** priorità = (1 − achievement) × leva causale della prospettiva (L&G 1.3, P 1.2, C 1.1, F 1.0) × severità × peso + 0.1 × ΔEBITDA previsto. Le azioni vengono da `playbook.json` (roadmap della tesi); sono incluse azioni "istituire la misurazione" per i KPI senza dato o stimati, e i driver a monte dalla strategy map.

**Comandi** (JDK e Python non sono nel PATH):
```powershell
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"; cd backend; .\mvnw.cmd test
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"; cd backend; .\mvnw.cmd spring-boot:run   # http://localhost:8080/swagger-ui.html
cd ml; .\.venv\Scripts\python.exe -m pytest -q tests; .\.venv\Scripts\python.exe -m pm_ml.train
powershell -ExecutionPolicy Bypass -File scripts\dev.ps1        # backend + frontend in due finestre
powershell -ExecutionPolicy Bypass -File scripts\test-all.ps1   # pytest + JUnit + lint + build + E2E (se lo stack è su)
docker compose up --build                                       # tutto in container, Postgres incluso
powershell -ExecutionPolicy Bypass -File scripts\build-exe.ps1  # dist\PerformanceMeter\PerformanceMeter.exe + zip
```

**Eseguibile Windows** (`scripts/build-exe.ps1`): jar del backend (librerie native ONNX ridotte a win-x64), frontend Next standalone copiato con robocopy (segue le junction, così il pacchetto resta spostabile), runtime Java da `jlink`, `node.exe`, launcher compilato con il `csc` di .NET Framework. Il launcher ascolta solo su 127.0.0.1 (porte preferite 18080/13000, altrimenti libere), genera a ogni avvio le password fra proxy e backend, tiene H2 e log in `data\` accanto all'exe, mette Java e Node in un Job Object (si chiudono anche se il launcher viene terminato) e consente una sola istanza (la seconda riapre il browser).

**Frontend (Fase 3)** — `frontend/`, Next.js 16.5 (App Router, Cache Components attivi), React 19, Tailwind 4, `motion`, Recharts, lucide-react.
- `src/app/api/pm/[...path]/route.ts`: **proxy server-side** verso `PM_API_URL` (default `http://localhost:8080`). Aggiunge HTTP Basic (`PM_API_USER`/`PM_API_PASSWORD`, default admin dev), timeout 15 s, errori di rete → ProblemDetail. Il browser non vede le credenziali e non serve CORS.
- `src/lib/`: `types.ts` (specchio dei DTO), `api.ts` (client tipizzato, `ApiError`), `use-api.ts` (i dati restano visibili e attenuati durante il refetch), `company-context.tsx` (azienda selezionata in localStorage; `bump()` dopo import o modifiche), `format.ts` (formati it-IT, unità del catalogo).
- Viste: `/` Panoramica (indice, previsione con P10–P90, 4 prospettive, drawer KPI con storico, tabella e formula), `/simulatore` (slider nelle unità del KPI con debounce di 90 ms e annullamento della richiesta precedente, propagazione, Shapley), `/insights` (raccomandazioni per fase, leve, explainability, DuPont), `/dati` (drag & drop CSV/JSON con dry-run, nuova azienda da template, survey NPS/Likert, editor di target e soglie, audit import).
- Colori dati: palette validata (skill dataviz) sulla superficie vetro: serie singola `#257de0`, polarità blu `#257de0` / rosso `#dc3c3d` con zero grigio, stati riservati good `#0aac23` / warning `#fbb315` / critical `#dc3c3d`, sempre con icona ed etichetta. Solo tema chiaro (scelta del design system).
- Nei pattern a due colonne usare `grid-cols-[minmax(0,…)_minmax(0,…)]` e colonne `grid min-w-0 grid-cols-1`: altrimenti tabelle e testi lunghi allargano la colonna e le card si sovrappongono.
- Next 16: prima di usare API Next leggere `frontend/node_modules/next/dist/docs/` (vedi `frontend/AGENTS.md`). Gli hook di navigazione vanno dentro `<Suspense>` (Cache Components).

```powershell
cd frontend; npm run dev     # http://localhost:3000 (con il backend avviato)
cd frontend; npm run build; npm run lint
```
