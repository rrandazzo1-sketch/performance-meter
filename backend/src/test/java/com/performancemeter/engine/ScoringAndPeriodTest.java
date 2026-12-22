package com.performancemeter.engine;

import com.performancemeter.domain.Company;
import com.performancemeter.domain.Enums.Direction;
import com.performancemeter.domain.Enums.Status;
import com.performancemeter.domain.FinancialStatement;
import com.performancemeter.engine.ScoringEngine.Evaluation;
import com.performancemeter.engine.ScoringEngine.Trend;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class ScoringAndPeriodTest {

    private final ScoringEngine scoring = new ScoringEngine();

    @ParameterizedTest
    @CsvSource({
            "HIGHER, 90, 100, GREEN",   // 90% → verde (soglia della tesi)
            "HIGHER, 80, 100, YELLOW",  // 80% → giallo
            "HIGHER, 70, 100, RED",     // 70% → rosso
            "LOWER, 11, 10, GREEN",     // 10/11 = 0.909
            "LOWER, 15, 10, RED"        // 10/15 = 0.667
    })
    void thesisThresholds(Direction dir, double actual, double target, Status expected) {
        assertThat(scoring.evaluate(dir, actual, null, target, null, 0.90, 0.75).status()).isEqualTo(expected);
    }

    @Test
    void perKpiOverrideScrapIsYellowAt65Percent() {
        Evaluation e = scoring.evaluate(Direction.LOWER, 15.0, null, 10.0, null, 0.80, 0.65);
        assertThat(e.achievement()).isCloseTo(0.6667, within(1e-3));
        assertThat(e.status()).isEqualTo(Status.YELLOW);
    }

    @Test
    void greenDowngradedToYellowWhenBelowTargetAndWorsening() {
        Evaluation e = scoring.evaluate(Direction.HIGHER, 95.0, 99.0, 100.0, null, 0.90, 0.75);
        assertThat(e.trend()).isEqualTo(Trend.WORSENING);
        assertThat(e.status()).isEqualTo(Status.YELLOW);
    }

    @Test
    void noDataAndNoTarget() {
        assertThat(scoring.evaluate(Direction.HIGHER, null, null, 10.0, null, 0.9, 0.75).status()).isEqualTo(Status.NO_DATA);
        assertThat(scoring.evaluate(Direction.HIGHER, 5.0, null, null, null, 0.9, 0.75).status()).isEqualTo(Status.NO_TARGET);
    }

    @Test
    void achievementIsCappedForDisplay() {
        assertThat(scoring.achievement(Direction.LOWER, -40.0, 120.0, null)).isEqualTo(ScoringEngine.DISPLAY_CAP);
        assertThat(scoring.achievement(Direction.HIGHER, 1000.0, 10.0, null)).isEqualTo(ScoringEngine.DISPLAY_CAP);
    }

    @Test
    void periodParsingAndComparison() {
        Period h1 = Period.parse("2025-H1");
        assertThat(h1.months()).isEqualTo(6);
        assertThat(h1.previousComparable().key()).isEqualTo("2024-H1");
        assertThat(Period.parse("2025-Q3").months()).isEqualTo(3);
        assertThat(Period.parse("2025-07").previousComparable().key()).isEqualTo("2024-07");
        assertThat(Period.parse("2024").days()).isEqualTo(365.0);
        List<Period> sorted = List.of(Period.parse("2025"), Period.parse("2025-H1"), Period.parse("2024")).stream().sorted().toList();
        assertThat(sorted).extracting(Period::key).containsExactly("2024", "2025-H1", "2025");
        assertThat(Period.isValid("2025-H3")).isFalse();
        assertThatThrownBy(() -> Period.parse("25")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void dupontIdentityHolds() {
        Company c = new Company("T", "t", "generic-manufacturing");
        FinancialStatement f = new FinancialStatement(c, "2024");
        f.setRevenue(1_000.0);
        f.setNetIncome(50.0);
        f.setTotalAssets(800.0);
        f.setEquity(400.0);
        f.setEbit(80.0);
        DuPontEngine.Factors x = new DuPontEngine().factors(f);
        assertThat(x.roe()).isCloseTo(50.0 / 400.0, within(1e-12));
        assertThat(x.netMargin() * x.assetTurnover() * x.equityMultiplier()).isCloseTo(x.roe(), within(1e-12));

        FinancialStatement g = new FinancialStatement(c, "2023");
        g.setRevenue(900.0);
        g.setNetIncome(30.0);
        g.setTotalAssets(800.0);
        g.setEquity(400.0);
        DuPontEngine.Result r = new DuPontEngine().analyze("2024", f, "2023", g);
        DuPontEngine.Attribution a = r.roeChangeAttribution();
        assertThat(a.marginShare() + a.turnoverShare() + a.leverageShare()).isCloseTo(1.0, within(1e-9));
    }

    @Test
    void surveys() {
        var nps = SurveyCalculator.nps0to10(List.of(10.0, 9.0, 8.0, 6.0, 10.0));
        assertThat(nps.nps()).isCloseTo(40.0, within(1e-9)); // 60% promotori − 20% detrattori
        assertThat(nps.npsIsProxy()).isFalse();
        var lik = SurveyCalculator.likert1to5(List.of(5.0, 4.0, 5.0, 4.64));
        assertThat(lik.csat()).isCloseTo(4.66, within(1e-9));
        assertThat(lik.nps()).isCloseTo(93.2, within(1e-9)); // proxy della tesi: media × 20
        assertThat(lik.npsIsProxy()).isTrue();
    }
}
