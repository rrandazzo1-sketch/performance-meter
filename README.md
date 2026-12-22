# Performance Meter

Misuratore di performance aziendali basato sulla **Digital Balanced Scorecard** della tesi
*Measuring Digital Performance in the Self-Adhesive Label Industry*, costruita su un caso di studio reale (un converter italiano di etichette autoadesive).
Serve per qualsiasi azienda, non solo per quella del caso di studio. Carichi bilanci, metriche operative e survey clienti, e l'app:

- **misura** fino a 39 KPI su 4 prospettive (finanziaria, cliente, processi interni, apprendimento e crescita) con le formule della tesi, semafori e raggiungimento del target;
- **prevede** EBITDA margin, ROS e crescita dei ricavi a 12 mesi, con intervallo P10–P90 e la quota di ogni driver (valori di Shapley);
- **simula** scenari What-If: sposti le leve (adozione CRM, integrazione sistemi, scarti…) e vedi l'effetto a catena in pochi millisecondi;
- **consiglia** azioni ordinate per priorità e per fase della roadmap (0–6, 6–18, 18–36 mesi), comprese quelle per iniziare a misurare ciò che manca.

Nel database c'è un'azienda demo anonima, *Etichette Demo S.r.l.*, con i dati del caso di studio (tesi, §4.5).

> Il modello predittivo è addestrato su un panel **sintetico** costruito sulla struttura causale della tesi.
> Indica direzione e ordine di grandezza degli effetti, non stime puntuali, e ogni risposta lo ricorda.

---

## Architettura

```
Browser ──► Next.js 16 (frontend/, :3000)
              │  /api/pm/* proxy server-side: aggiunge le credenziali, il browser non le vede
              ▼
            Spring Boot 4 · Java 21 (backend/, :8080)
              ├─ motore KPI deterministico (formule della tesi), scoring, DuPont
              ├─ inferenza ONNX in-process + Shapley esatto per gruppi di driver
              ├─ propagazione lungo la strategy map, raccomandazioni
              ▼
            PostgreSQL (Docker) · H2 su file (sviluppo locale)

ml/ (Python, solo offline): panel sintetico → training con vincoli di monotonia → modelli .onnx in ml/models/
```

| Cartella | Contenuto |
|---|---|
| `backend/` | API REST `/api/v1`, Swagger su `/swagger-ui.html`, test JUnit 5 + Mockito |
| `frontend/` | Panoramica, Simulatore What-If, Insights e azioni, Dati e configurazione |
| `ml/` | Generatore del dataset, training, export ONNX, `model_card.json` con le metriche |
| `launcher/` | Launcher Windows (`PerformanceMeter.exe`) e icona |
| `scripts/` | Avvio locale, build dell'eseguibile, verifica completa, test end-to-end |
| `docs/METODOLOGIA.md` | KPI, formule, target, scelte di progetto e discrepanze trovate nella tesi |

---

## Avvio

### Opzione 1: eseguibile Windows (consigliata per chi usa l'app)

Scarica ed estrai `PerformanceMeter-win-x64.zip`, poi fai doppio clic su **`PerformanceMeter.exe`**.
Non serve installare Java né Node: un runtime Java ridotto e Node sono inclusi nella cartella.
Si apre una piccola finestra di controllo e, dopo qualche secondo, il browser su http://127.0.0.1:13000.
Per fermare l'app basta chiudere la finestra.

- I dati (database e log) restano nella cartella `data` accanto all'eseguibile: per un backup o per spostare l'app copia l'intera cartella.
- L'app accetta connessioni solo da questo computer. Le password interne fra interfaccia e motore di calcolo sono generate a ogni avvio.
- Se le porte 13000 o 18080 sono occupate, il launcher ne sceglie altre in automatico.

Per creare il pacchetto dai sorgenti (servono JDK 21 e Node.js):

```powershell
powershell -ExecutionPolicy Bypass -File scripts\build-exe.ps1
```

Il risultato è in `dist\PerformanceMeter\` e nell'archivio `dist\PerformanceMeter-win-x64.zip` (circa 140 MB).
Il launcher (`launcher/PerformanceMeter.cs`) è compilato con il compilatore C# incluso in Windows: non richiede SDK aggiuntivi.

### Opzione 2: Docker (un solo comando)

Serve [Docker Desktop](https://www.docker.com/products/docker-desktop/).

```powershell
copy .env.example .env      # poi cambia le password
docker compose up --build
```

Apri http://localhost:3000. Il primo avvio scarica le immagini e compila tutto (qualche minuto).
I dati restano nel volume `pgdata`; `docker compose down -v` li cancella.

### Opzione 3: sviluppo, da VS Code o Visual Studio

Requisiti: **JDK 21** (`winget install EclipseAdoptium.Temurin.21.JDK`) e **Node.js 20+**.
Python serve solo per riaddestrare i modelli: quelli già addestrati sono in `ml/models/`.

```powershell
powershell -ExecutionPolicy Bypass -File scripts\dev.ps1
```

Lo script apre due finestre (backend su :8080, frontend su :3000) e poi il browser. In alternativa, a mano:

```powershell
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"; cd backend; .\mvnw.cmd spring-boot:run
```

```powershell
cd frontend; npm install; npm run dev
```

In locale il database è H2 su file (`backend/data/`) e non serve installare nulla.

**Utenti di sviluppo** (Swagger e API dirette): `admin` / `admin-dev` (lettura e scrittura), `viewer` / `viewer-dev` (sola lettura e What-If).
In produzione vanno cambiati con le variabili `PM_ADMIN_USER`, `PM_ADMIN_PASSWORD`, `PM_VIEWER_USER`, `PM_VIEWER_PASSWORD`.

---

## Caricare i dati di un'azienda

1. **Dati e configurazione → Nuova azienda**: scegli un template (PMI manifatturiera generica, oppure converter di etichette come nella tesi).
2. **Carica dati aziendali**: CSV o JSON in formato lungo, una riga per valore:

```csv
period;code;value;quality;source;note
2024;fin.revenue;10.800.000;;Bilancio 2024;
2024;fin.ebit;860.000;;Bilancio 2024;
2024;SCRAP;6,5;MEASURED;MES;
2025;crm_active_users;18;MEASURED;Log CRM;
```

- `period`: `2024`, `2025-H1`, `2025-Q3` oppure `2025-07`.
- `code`: un KPI (`SCRAP`, `OEE`…), un componente grezzo (`crm_active_users`) o una voce di bilancio (`fin.revenue`, `fin.ebit`, `fin.trade_receivables`…). L'elenco completo è in Swagger, `GET /api/v1/kpi-definitions`.
- Separatore `,` (numeri con il punto) oppure `;` (numeri all'italiana, come gli export di Excel).
- **Solo verifica** controlla il file senza salvarlo; gli errori sono segnalati riga per riga.

3. **Survey clienti**: incolla i punteggi NPS (0–10) o Likert (1–5).
4. **Target e soglie**: ricalibra target, soglie verde/gialla e KPI attivi sull'azienda.

---

## Verifiche

```powershell
powershell -ExecutionPolicy Bypass -File scripts\test-all.ps1
```

Lo script esegue:

| Suite | Cosa verifica |
|---|---|
| `ml/tests` (pytest, 4) | Coerenza del panel sintetico, J-curve, direzione causale, **monotonia dei modelli** |
| `backend` (JUnit, 30) | Formule sui numeri della tesi (EBITDA margin 16,89%, ROS 9,73%, CCC…), semafori, periodi, Shapley, import, API e sicurezza |
| `frontend` | ESLint e build di produzione con controllo dei tipi |
| `scripts/e2e-smoke.mjs` (32 controlli) | Se lo stack è avviato: crea un'azienda, importa un CSV italiano con un errore voluto, verifica i KPI calcolati, la previsione ONNX, la somma degli Shapley, la monotonia del What-If e le raccomandazioni, poi la cancella |

Il test end-to-end si può lanciare da solo, anche contro un altro host:

```powershell
node scripts\e2e-smoke.mjs
```

---

## Riaddestrare i modelli

```powershell
cd ml
py -3.12 -m venv .venv; .\.venv\Scripts\pip install -r requirements.txt
.\.venv\Scripts\python.exe -m pytest -q tests
.\.venv\Scripts\python.exe -m pm_ml.train
```

Oppure con Docker: `docker compose --profile training run --rm ml-train`.
Il training scrive i nuovi `.onnx` e `model_card.json` in `ml/models/`; il backend li carica al riavvio.

Per ogni target il modello è scelto sul set di calibrazione fra un gradient boosting monotono e una regressione lineare a segni vincolati.
I vincoli vengono dalla strategy map della tesi: più adozione digitale, qualità dei dati, OEE o soddisfazione clienti non possono peggiorare gli esiti previsti.
La validazione separa le aziende fra training e test e aggiunge un holdout temporale; le metriche sono in `model_card.json`.

---

## Limiti noti

- **Modello sintetico.** Le previsioni sono direzionali finché il modello non viene ricalibrato su dati reali di più aziende.
- **Pochi dati, indice parziale.** Con pochi KPI misurati l'indice è parziale: la panoramica lo segnala sotto il 60% di copertura.
- **Dati mancanti nella tesi.** Mancano utile netto e totale attivo dell'azienda del caso di studio, quindi la DuPont della demo resta vuota. Il ROI pubblicato non è coerente con il ROS (vedi `docs/METODOLOGIA.md` §2.9).
