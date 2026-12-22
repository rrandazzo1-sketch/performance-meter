package com.performancemeter.service;

import com.performancemeter.api.dto.Dtos.HistoryPointDto;
import com.performancemeter.api.dto.Dtos.KpiHistoryDto;
import com.performancemeter.api.dto.Dtos.KpiResultDto;
import com.performancemeter.api.dto.Dtos.PerspectiveScoreDto;
import com.performancemeter.api.dto.Dtos.ScorecardDto;
import com.performancemeter.catalog.KpiCatalog;
import com.performancemeter.catalog.KpiDefinition;
import com.performancemeter.domain.Company;
import com.performancemeter.domain.Enums.Perspective;
import com.performancemeter.domain.Enums.Status;
import com.performancemeter.domain.KpiConfig;
import com.performancemeter.engine.DuPontEngine;
import com.performancemeter.engine.KpiEngine;
import com.performancemeter.engine.Period;
import com.performancemeter.engine.ScoringEngine;
import com.performancemeter.engine.ScoringEngine.Evaluation;
import com.performancemeter.repository.FinancialStatementRepository;
import com.performancemeter.repository.KpiConfigRepository;
import com.performancemeter.repository.MetricInputRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Costruisce la Digital Balanced Scorecard one-page (§2.4.7, §4.7) per un'azienda a una data. */
@Service
public class ScorecardService {

    public static final String SCORING_NOTE = "Semafori: soglie della tesi (verde ≥ 90% del target, giallo 75-90%, rosso < 75%) "
            + "con override per KPI. Punteggi di prospettiva e complessivo: media pesata degli achievement (cap 100%) — "
            + "regola di aggregazione dell'app, non definita dalla tesi.";

    private final CompanyService companyService;
    private final FinancialStatementRepository fins;
    private final MetricInputRepository metrics;
    private final KpiConfigRepository configs;
    private final KpiEngine engine;
    private final ScoringEngine scoring;
    private final DuPontEngine dupont;
    private final KpiCatalog catalog;

    public ScorecardService(CompanyService companyService, FinancialStatementRepository fins,
                            MetricInputRepository metrics, KpiConfigRepository configs, KpiEngine engine,
                            ScoringEngine scoring, DuPontEngine dupont, KpiCatalog catalog) {
        this.companyService = companyService;
        this.fins = fins;
        this.metrics = metrics;
        this.configs = configs;
        this.engine = engine;
        this.scoring = scoring;
        this.dupont = dupont;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public CompanyDataset dataset(Long companyId) {
        Company c = companyService.entity(companyId);
        return new CompanyDataset(c, fins.findByCompanyId(companyId), metrics.findByCompanyId(companyId),
                configs.findByCompanyId(companyId), engine);
    }

    @Transactional(readOnly = true)
    public ScorecardDto scorecard(Long companyId, String asOf) {
        CompanyDataset ds = dataset(companyId);
        Period at = ds.resolveAsOf(asOf);
        List<KpiResultDto> results = evaluateAll(ds, at);
        Map<Perspective, Double> weights = ds.company().perspectiveWeights();
        Map<String, KpiConfig> cfg = new java.util.HashMap<>();
        results.forEach(r -> ds.config(r.code()).ifPresent(k -> cfg.put(r.code(), k)));

        List<PerspectiveScoreDto> perspectives = new ArrayList<>();
        double overallNum = 0, overallDen = 0;
        for (Perspective p : Perspective.values()) {
            List<KpiResultDto> ks = results.stream().filter(r -> r.perspective() == p).toList();
            double num = 0, den = 0;
            for (KpiResultDto r : ks) {
                if (r.achievement() != null) {
                    double w = cfg.containsKey(r.code()) ? cfg.get(r.code()).getWeight() : 1.0;
                    num += w * Math.min(ScoringEngine.AGGREGATION_CAP, r.achievement());
                    den += w;
                }
            }
            Double score = den > 0 ? num / den * 100.0 : null;
            double w = weights.getOrDefault(p, 0.25);
            if (score != null) {
                overallNum += w * score;
                overallDen += w;
            }
            perspectives.add(new PerspectiveScoreDto(p, p.label(), w, round(score), counts(ks), ks));
        }
        long withData = results.stream().filter(r -> r.value() != null).count();
        return new ScorecardDto(companyId, ds.company().getName(), at.key(),
                overallDen > 0 ? round(overallNum / overallDen) : null,
                results.isEmpty() ? 0 : round((double) withData / results.size() * 100.0),
                counts(results), perspectives,
                ds.periods().stream().map(Period::key).toList(), SCORING_NOTE);
    }

    /** Valuta tutti i KPI attivi (non ausiliari) dell'azienda alla data. */
    public List<KpiResultDto> evaluateAll(CompanyDataset ds, Period at) {
        List<KpiResultDto> out = new ArrayList<>();
        for (KpiDefinition d : catalog.all()) {
            Optional<KpiConfig> k = ds.config(d.code());
            if (k.isEmpty() || !k.get().isActive() || d.auxiliary()) continue;
            out.add(evaluate(ds, at, d, k.get()));
        }
        return out;
    }

    public KpiResultDto evaluate(CompanyDataset ds, Period at, KpiDefinition d, KpiConfig k) {
        Optional<CompanyDataset.ValueAt> cur = ds.latest(d.code(), at);
        Optional<CompanyDataset.ValueAt> prev = cur.flatMap(v -> ds.previous(d.code(), v.period()));
        Double value = cur.map(v -> v.value().value()).orElse(null);
        Double prevValue = prev.map(v -> v.value().value()).orElse(null);
        Evaluation e = scoring.evaluate(d.direction(), value, prevValue, k.getTarget(), k.getTargetMax(),
                k.getGreenFrom(), k.getYellowFrom());
        String note = cur.map(v -> v.value().note()).orElse(null);
        if (cur.isEmpty() && "PROSPECTIVE".equals(prospectiveHint(d))) {
            note = "KPI prospettico: target da benchmark, baseline non ancora disponibile";
        }
        return new KpiResultDto(d.code(), d.name(), d.perspective(), d.unit(), d.direction(), d.kind(),
                round4(value), cur.map(v -> v.period().key()).orElse(null),
                cur.map(v -> v.value().quality()).orElse(null), note,
                round4(prevValue), prev.map(v -> v.period().key()).orElse(null),
                k.getTarget(), k.getTargetMax(), round4(e.achievement()), e.status(), e.reason(), e.trend(),
                k.getOwner(), d.formula(), d.thesisRef());
    }

    private static String prospectiveHint(KpiDefinition d) {
        return switch (d.code()) {
            case "ECOM_CONV", "DIG_CLV", "CAC", "REPEAT", "DIG_REV", "RETENTION" -> "PROSPECTIVE";
            default -> null;
        };
    }

    @Transactional(readOnly = true)
    public KpiHistoryDto history(Long companyId, String code) {
        KpiDefinition d = catalog.get(code);
        CompanyDataset ds = dataset(companyId);
        KpiConfig k = ds.config(code).orElse(null);
        List<HistoryPointDto> pts = new ArrayList<>();
        for (CompanyDataset.ValueAt v : ds.history(code)) {
            Double value = v.value() != null && v.value().present() ? v.value().value() : null;
            if (value == null) continue;
            Evaluation e = k == null ? null : scoring.evaluate(d.direction(), value, null, k.getTarget(),
                    k.getTargetMax(), k.getGreenFrom(), k.getYellowFrom());
            pts.add(new HistoryPointDto(v.period().key(), round4(value), v.value().quality(),
                    e == null ? null : round4(e.achievement()), e == null ? null : e.status()));
        }
        return new KpiHistoryDto(code, d.name(), d.unit(), k == null ? null : k.getTarget(), pts);
    }

    @Transactional(readOnly = true)
    public DuPontEngine.Result dupont(Long companyId, String period) {
        CompanyDataset ds = dataset(companyId);
        Period p = period != null && !period.isBlank() ? Period.parse(period)
                : ds.periods().descendingSet().stream().filter(q -> ds.financial(q) != null).findFirst()
                .orElseThrow(() -> new IllegalStateException("Nessun bilancio caricato per l'azienda"));
        Period prev = null;
        for (Period q : ds.periods().headSet(p, false).descendingSet()) {
            if (q.months() == p.months() && ds.financial(q) != null) {
                prev = q;
                break;
            }
        }
        return dupont.analyze(p.key(), ds.financial(p), prev == null ? null : prev.key(),
                prev == null ? null : ds.financial(prev));
    }

    private static Map<Status, Long> counts(List<KpiResultDto> rs) {
        Map<Status, Long> m = new EnumMap<>(Status.class);
        for (Status s : Status.values()) m.put(s, 0L);
        m.putAll(rs.stream().collect(Collectors.groupingBy(KpiResultDto::status, () -> new EnumMap<>(Status.class),
                Collectors.counting())));
        return m;
    }

    static Double round(Double v) {
        return v == null ? null : Math.round(v * 10.0) / 10.0;
    }

    static Double round4(Double v) {
        return v == null ? null : Math.round(v * 10000.0) / 10000.0;
    }
}
