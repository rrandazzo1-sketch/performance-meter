package com.performancemeter.seed;

import com.performancemeter.api.dto.Dtos.CreateCompanyRequest;
import com.performancemeter.config.PmProperties;
import com.performancemeter.domain.Company;
import com.performancemeter.domain.Enums.DataQuality;
import com.performancemeter.domain.FinancialStatement;
import com.performancemeter.repository.CompanyRepository;
import com.performancemeter.repository.FinancialStatementRepository;
import com.performancemeter.service.CompanyService;
import com.performancemeter.service.ImportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tenant demo anonimo "Etichette Demo S.r.l." con i dati del caso di studio della tesi (§3.3, §4.5, Fig. 5-8).
 * Scelta concordata: si usano le tabelle del §4.5 (bilanci e calcoli verificabili), non le baseline della Fig. 8.
 * Le grandezze non pubblicate in tesi (EBIT, ammortamenti, ricavi delle vendite 2020-21 e H1 2025) sono ricavate
 * dai rapporti riportati (ROS, EBITDA, EBITDA margin) e marcate nella fonte.
 */
@Component
public class DemoSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoSeeder.class);
    private static final String SRC_FIN = "Tesi §4.5 (Cerved / Centrale dei Bilanci)";
    private static final String SRC_DERIVED = "Tesi §4.5 — EBIT, ammortamenti e ricavi delle vendite ricavati da ROS, EBITDA ed EBITDA margin riportati";

    private final PmProperties props;
    private final CompanyRepository companies;
    private final CompanyService companyService;
    private final FinancialStatementRepository fins;
    private final ImportService imports;

    public DemoSeeder(PmProperties props, CompanyRepository companies, CompanyService companyService,
                      FinancialStatementRepository fins, ImportService imports) {
        this.props = props;
        this.companies = companies;
        this.companyService = companyService;
        this.fins = fins;
        this.imports = imports;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!props.demo().seed() || companies.findFirstByDemoTrue().isPresent()) {
            return;
        }
        Company c = companyService.create(new CreateCompanyRequest("Etichette Demo S.r.l. (caso di studio)",
                "Etichette autoadesive premium (wine & spirits, food, cosmetica)", "label-converter", 0.03));
        c.setDemo(true);

        // periodo, valore produzione, EBITDA, EBITDA margin % (su ricavi vendite), ROS % (su ricavi vendite), patrimonio netto
        annual(c, "2020", 3_834_000, 590_000, 15.99, 9.50, 1_064_000);
        annual(c, "2021", 4_616_000, 559_000, 12.93, 10.80, 1_317_000);
        annual(c, "2022", 5_340_000, 516_000, 10.45, 5.20, 1_396_000);
        annual(c, "2023", 5_368_000, 544_000, 11.56, 3.70, 1_213_000);
        annual(c, "2024", 5_539_000, 933_000, 16.89, 9.73, 1_482_000);
        annual(c, "2025-H1", 3_405_000, 453_000, 15.33, 6.19, 1_627_000);

        // capitale circolante (§4.5): ricavi delle vendite, rimanenze, crediti, debiti fornitori, COGS
        workingCapital(c, "2022", 4_938_086, 486_520, 2_084_125, 2_748_781, 3_689_571);
        workingCapital(c, "2023", 4_704_000, 470_000, 2_106_000, 3_378_000, 3_960_000);
        workingCapital(c, "2024", 5_523_000, 530_000, 2_683_000, 3_088_000, 4_291_000);

        // investimenti digitali (§3.3.2) e ricavi digitali (e-commerce non ancora attivo)
        FinancialStatement f24 = fins.findByCompanyIdAndPeriod(c.getId(), "2024").orElseThrow();
        f24.setDigitalInvestment(120_832.40 + 1_684.80);
        f24.setDigitalRevenue(0.0);
        FinancialStatement h1 = fins.findByCompanyIdAndPeriod(c.getId(), "2025-H1").orElseThrow();
        h1.setDigitalInvestment(58_712.50 + 1_684.80);
        h1.setDigitalRevenue(0.0);

        // ROI riportato dalla tesi (Tab. 3): non ricalcolabile senza il debito netto, che la tesi non riporta
        String roiNote = "ROI riportato in Tab. 3; 2022-2023 'negativo' senza valore numerico (vedi docs/METODOLOGIA.md §2.9)";
        metric(c, "2020", "ROI", 2.5, DataQuality.REPORTED, "Tesi Tab. 3", roiNote);
        metric(c, "2021", "ROI", 0.2, DataQuality.REPORTED, "Tesi Tab. 3", roiNote);
        metric(c, "2024", "ROI", 12.44, DataQuality.REPORTED, "Tesi Tab. 3", roiNote);
        metric(c, "2025-H1", "ROI", 10.73, DataQuality.REPORTED, "Tesi Tab. 3", "semestrale, non annualizzato");

        // processi interni (FY2024, §3.3.5)
        metric(c, "2024", "SCRAP", 15, DataQuality.ESTIMATED, "Tesi §3.3.5", "stima dai report qualità, non tracciata nel MES");
        metric(c, "2024", "ARTWORK_LT", 15, DataQuality.ESTIMATED, "Tesi §3.3.5", "da interviste e commesse campione (1 giorno di approvazione cliente)");
        metric(c, "2024", "SUST_MAT", 50, DataQuality.MEASURED, "Tesi §3.3.5", "100% dei supporti carta FSC");
        // stato a Q4 2025 / gen 2026
        metric(c, "2025", "DIG_WF", 30, DataQuality.ESTIMATED, "Tesi §3.3.5", "<30% end-to-end senza intervento manuale (il '100%' indica solo la presenza di strumenti)");
        metric(c, "2025", "SYS_INT", 50, DataQuality.ESTIMATED, "Tesi §3.3.5, §4.4", "stima IT: <50% dei flussi automatici");
        metric(c, "2025", "O2D", 18, DataQuality.ESTIMATED, "Tesi Fig. 8", null);
        metric(c, "2025", "DIG_ORDER_PROC", 24, DataQuality.ESTIMATED, "Tesi Fig. 8", null);

        // cliente (survey dic. 2025, §3.3.3)
        metric(c, "2025", "CSAT", 4.66, DataQuality.MEASURED, "Survey clienti dic. 2025", "27 item Likert 1-5");
        metric(c, "2025", "NPS", 93.2, DataQuality.ESTIMATED, "Survey clienti dic. 2025", "proxy NPS = media Likert × 20 (§3.3.3)");

        // learning & growth (gen. 2026, log di sistema + questionario interno, §3.3.5)
        metric(c, "2025", "bi_active_users", 6.5, DataQuality.MEASURED, "Log Power BI", "6-7 utenti regolari");
        metric(c, "2025", "bi_target_users", 20, DataQuality.ESTIMATED, "Tesi §3.3.5", "popolazione target ~20 persone");
        metric(c, "2025", "crm_active_users", 15, DataQuality.MEASURED, "Log CRM MBO", null);
        metric(c, "2025", "crm_registered_users", 30, DataQuality.MEASURED, "Log CRM MBO", null);
        metric(c, "2025", "ECOM_PROF", 1.42, DataQuality.MEASURED, "Questionario interno gen. 2026", "autovalutazione, 12 risposte");
        metric(c, "2025", "DIG_COMP", 2.98, DataQuality.MEASURED, "Questionario interno gen. 2026", "autovalutazione, 12 risposte");
        metric(c, "2025", "DATA_Q", 70, DataQuality.ESTIMATED, "Audit informale ERP/CERM/CRM", "ERP 75-80%, CERM 70-75%, CRM 60-70%");
        metric(c, "2025", "TOOL_SAT", 4.42, DataQuality.ESTIMATED, "Tesi Fig. 8", null);

        log.info("Tenant demo creato: {} (id {})", c.getName(), c.getId());
    }

    private void annual(Company c, String period, double revenue, double ebitda, double ebitdaMarginPct,
                        double rosPct, double equity) {
        double sales = ebitda / (ebitdaMarginPct / 100.0);
        double ebit = rosPct / 100.0 * sales;
        FinancialStatement f = new FinancialStatement(c, period);
        f.setRevenue(revenue);
        f.setSalesRevenue(Math.round(sales) * 1.0);
        f.setEbit(Math.round(ebit) * 1.0);
        f.setDepreciation(Math.round(ebitda - ebit) * 1.0);
        f.setOperatingCosts(revenue - ebitda);
        f.setEquity(equity);
        f.setSource(SRC_DERIVED);
        fins.save(f);
    }

    private void workingCapital(Company c, String period, double sales, double inventory, double receivables,
                                double payables, double cogs) {
        FinancialStatement f = fins.findByCompanyIdAndPeriod(c.getId(), period).orElseThrow();
        f.setSalesRevenue(sales);
        f.setInventory(inventory);
        f.setTradeReceivables(receivables);
        f.setTradePayables(payables);
        f.setCogs(cogs);
        f.setSource(SRC_FIN);
    }

    private void metric(Company c, String period, String code, double value, DataQuality q, String src, String note) {
        imports.upsertMetric(c, period, code, value, q, src, note);
    }
}
