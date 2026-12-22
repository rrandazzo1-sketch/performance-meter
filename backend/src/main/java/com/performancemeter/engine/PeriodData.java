package com.performancemeter.engine;

import com.performancemeter.domain.FinancialStatement;
import com.performancemeter.domain.MetricInput;

import java.util.Map;

/**
 * Tutti gli input disponibili per calcolare i KPI di un periodo.
 *
 * @param fin                     bilancio del periodo (può essere null)
 * @param prevFin                 bilancio del periodo comparabile dell'anno precedente (può essere null)
 * @param metrics                 metriche del periodo per codice
 * @param cumulativeDigitalInvestment investimenti digitali cumulati fino al periodo incluso (€)
 */
public record PeriodData(Period period, FinancialStatement fin, FinancialStatement prevFin,
                         Map<String, MetricInput> metrics, double cumulativeDigitalInvestment) {
}
