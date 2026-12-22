package com.performancemeter.service;

import com.performancemeter.domain.Company;
import com.performancemeter.domain.FinancialStatement;
import com.performancemeter.domain.KpiConfig;
import com.performancemeter.domain.MetricInput;
import com.performancemeter.engine.KpiEngine;
import com.performancemeter.engine.KpiEngine.ComputedValue;
import com.performancemeter.engine.Period;
import com.performancemeter.engine.PeriodData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Snapshot in memoria dei dati di un'azienda, con calcolo dei KPI per periodo (memoizzato) e
 * semantica "as-of": per ogni KPI si usa il valore più recente disponibile fino al periodo richiesto
 * (le prospettive hanno cadenze diverse: finanza annuale/semestrale, digitale continua — §2.3.5).
 */
public final class CompanyDataset {

    public record ValueAt(Period period, ComputedValue value) {
    }

    private final Company company;
    private final Map<Period, FinancialStatement> financials = new TreeMap<>();
    private final Map<Period, Map<String, MetricInput>> metrics = new TreeMap<>();
    private final Map<String, KpiConfig> configs = new HashMap<>();
    private final TreeSet<Period> periods = new TreeSet<>();
    private final Map<Period, Map<String, ComputedValue>> cache = new HashMap<>();
    private final KpiEngine engine;

    public CompanyDataset(Company company, List<FinancialStatement> fins, List<MetricInput> mets,
                          List<KpiConfig> cfgs, KpiEngine engine) {
        this.company = company;
        this.engine = engine;
        for (FinancialStatement f : fins) {
            Period p = Period.parse(f.getPeriod());
            financials.put(p, f);
            periods.add(p);
        }
        for (MetricInput m : mets) {
            Period p = Period.parse(m.getPeriod());
            metrics.computeIfAbsent(p, k -> new HashMap<>()).put(m.getCode(), m);
            periods.add(p);
        }
        cfgs.forEach(c -> configs.put(c.getKpiCode(), c));
    }

    public Company company() {
        return company;
    }

    public TreeSet<Period> periods() {
        return periods;
    }

    public Optional<KpiConfig> config(String code) {
        return Optional.ofNullable(configs.get(code));
    }

    public FinancialStatement financial(Period p) {
        return financials.get(p);
    }

    public Period resolveAsOf(String asOf) {
        if (asOf != null && !asOf.isBlank()) {
            return Period.parse(asOf);
        }
        if (periods.isEmpty()) {
            throw new IllegalStateException("Nessun dato caricato per l'azienda: importare bilanci o metriche");
        }
        return periods.last();
    }

    public Map<String, ComputedValue> computeAt(Period p) {
        return cache.computeIfAbsent(p, this::compute);
    }

    private Map<String, ComputedValue> compute(Period p) {
        FinancialStatement fin = financials.get(p);
        FinancialStatement prev = null;
        try {
            prev = financials.get(p.previousComparable());
        } catch (IllegalArgumentException ignored) {
            // nessun periodo comparabile
        }
        PeriodData data = new PeriodData(p, fin, prev, metrics.getOrDefault(p, Map.of()), cumulativeInvestment(p));
        return engine.computeAll(data);
    }

    /** Investimenti digitali cumulati fino a p: bilanci annuali + periodi infra-annuali di anni senza bilancio annuale. */
    double cumulativeInvestment(Period p) {
        double sum = 0;
        for (Map.Entry<Period, FinancialStatement> e : financials.entrySet()) {
            Period q = e.getKey();
            if (q.end().isAfter(p.end()) || e.getValue().getDigitalInvestment() == null) continue;
            if (q.isAnnual() || !hasAnnual(q.end().getYear())) {
                sum += e.getValue().getDigitalInvestment();
            }
        }
        return sum;
    }

    private boolean hasAnnual(int year) {
        return financials.keySet().stream().anyMatch(q -> q.isAnnual() && q.end().getYear() == year);
    }

    /** Valore più recente del KPI con periodo ≤ asOf. */
    public Optional<ValueAt> latest(String code, Period asOf) {
        for (Period p : periods.headSet(asOf, true).descendingSet()) {
            ComputedValue v = computeAt(p).get(code);
            if (v != null && v.present()) {
                return Optional.of(new ValueAt(p, v));
            }
        }
        return Optional.empty();
    }

    /** Valore precedente dello stesso KPI su un periodo della stessa durata, anteriore a {@code before}. */
    public Optional<ValueAt> previous(String code, Period before) {
        for (Period p : periods.headSet(before, false).descendingSet()) {
            if (p.months() != before.months()) continue;
            ComputedValue v = computeAt(p).get(code);
            if (v != null && v.present()) {
                return Optional.of(new ValueAt(p, v));
            }
        }
        return Optional.empty();
    }

    public List<ValueAt> history(String code) {
        List<ValueAt> out = new ArrayList<>();
        for (Period p : periods) {
            out.add(new ValueAt(p, computeAt(p).get(code)));
        }
        return out;
    }
}
