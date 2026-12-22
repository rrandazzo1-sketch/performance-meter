package com.performancemeter.engine;

import com.performancemeter.catalog.KpiCatalog;
import com.performancemeter.domain.Company;
import com.performancemeter.domain.Enums.DataQuality;
import com.performancemeter.domain.FinancialStatement;
import com.performancemeter.domain.MetricInput;
import com.performancemeter.engine.KpiEngine.ComputedValue;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Verifica le formule del motore KPI sui valori pubblicati nella tesi (§4.5). */
class KpiEngineTest {

    private final KpiEngine engine = new KpiEngine(new KpiCatalog());
    private final Company c = new Company("Test", "test", "generic-manufacturing");

    private FinancialStatement fy(String period, double revenue, double sales, double ebitda, double rosPct) {
        FinancialStatement f = new FinancialStatement(c, period);
        double ebit = rosPct / 100 * sales;
        f.setRevenue(revenue);
        f.setSalesRevenue(sales);
        f.setEbit(ebit);
        f.setDepreciation(ebitda - ebit);
        return f;
    }

    @Test
    void workingCapitalCycle2022MatchesThesis() {
        FinancialStatement f = fy("2022", 5_340_000, 4_938_086, 516_000, 5.2);
        f.setInventory(486_520.0);
        f.setTradeReceivables(2_084_125.0);
        f.setTradePayables(2_748_781.0);
        f.setCogs(3_689_571.0);
        Map<String, ComputedValue> v = engine.computeAll(new PeriodData(Period.parse("2022"), f, null, Map.of(), 0));
        assertThat(v.get("DIO").value()).isCloseTo(48.1, within(0.1));
        assertThat(v.get("DSO").value()).isCloseTo(154.0, within(0.1));
        assertThat(v.get("DPO").value()).isCloseTo(271.9, within(0.2));
        assertThat(v.get("CCC").value()).isCloseTo(-69.8, within(0.3));
    }

    @Test
    void margins2024MatchThesis() {
        FinancialStatement f24 = fy("2024", 5_539_000, 5_523_000, 933_000, 9.73);
        FinancialStatement f23 = fy("2023", 5_368_000, 4_704_000, 544_000, 3.7);
        Map<String, ComputedValue> v = engine.computeAll(new PeriodData(Period.parse("2024"), f24, f23, Map.of(), 0));
        assertThat(v.get("EBITDA_M").value()).isCloseTo(16.89, within(0.01));
        assertThat(v.get("ROS").value()).isCloseTo(9.73, within(0.01));
        assertThat(v.get("EBITDA").value()).isCloseTo(933_000, within(1.0));
        assertThat(v.get("REV_G").value()).isCloseTo(3.19, within(0.01));
        assertThat(v.get("ROS").note()).isNull();
    }

    @Test
    void ratiosFromComponentsAndDirectMetricsTakePrecedence() {
        Map<String, MetricInput> m = Map.of(
                "crm_active_users", new MetricInput(c, "2025", "crm_active_users", 15, DataQuality.MEASURED),
                "crm_registered_users", new MetricInput(c, "2025", "crm_registered_users", 30, DataQuality.MEASURED),
                "bi_active_users", new MetricInput(c, "2025", "bi_active_users", 6.5, DataQuality.MEASURED),
                "bi_target_users", new MetricInput(c, "2025", "bi_target_users", 20, DataQuality.ESTIMATED),
                "SCRAP", new MetricInput(c, "2025", "SCRAP", 15, DataQuality.ESTIMATED));
        Map<String, ComputedValue> v = engine.computeAll(new PeriodData(Period.parse("2025"), null, null, m, 0));
        assertThat(v.get("CRM_ADOPT").value()).isEqualTo(50.0);
        assertThat(v.get("BI_ADOPT").value()).isEqualTo(32.5);
        assertThat(v.get("BI_ADOPT").quality()).isEqualTo(DataQuality.ESTIMATED); // qualità = peggiore dei componenti
        assertThat(v.get("SCRAP").value()).isEqualTo(15.0);
        assertThat(v.get("DIG_ADOPT_IDX").value()).isCloseTo((0.325 + 0.5) / 2 * 100, within(1e-9));
    }

    @Test
    void semesterReturnRatiosAreFlaggedButMarginsAreNot() {
        FinancialStatement h1 = fy("2025-H1", 3_405_000, 2_954_990, 453_000, 6.19);
        h1.setTotalAssets(6_000_000.0);
        Map<String, ComputedValue> v = engine.computeAll(new PeriodData(Period.parse("2025-H1"), h1, null, Map.of(), 0));
        assertThat(v.get("ROA").note()).contains("non annualizzato");
        assertThat(v.get("EBITDA_M").note()).isNull();
    }

    @Test
    void missingInputsYieldNoValue() {
        Map<String, ComputedValue> v = engine.computeAll(new PeriodData(Period.parse("2024"), null, null, Map.of(), 0));
        assertThat(v.get("ROS") == null || !v.get("ROS").present()).isTrue();
        assertThat(v.get("CCC") == null || !v.get("CCC").present()).isTrue();
    }
}
