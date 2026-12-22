package com.performancemeter.service;

import com.performancemeter.api.dto.Dtos.ChangedDriverDto;
import com.performancemeter.api.dto.Dtos.DriverContributionDto;
import com.performancemeter.api.dto.Dtos.FeatureValueDto;
import com.performancemeter.api.dto.Dtos.ForecastDto;
import com.performancemeter.api.dto.Dtos.LeverDto;
import com.performancemeter.api.dto.Dtos.TargetDeltaDto;
import com.performancemeter.api.dto.Dtos.TargetForecastDto;
import com.performancemeter.api.dto.Dtos.WhatIfDto;
import com.performancemeter.api.dto.Dtos.WhatIfRequest;
import com.performancemeter.catalog.KpiCatalog;
import com.performancemeter.catalog.KpiDefinition;
import com.performancemeter.domain.KpiConfig;
import com.performancemeter.engine.Period;
import com.performancemeter.ml.ModelArtifacts.FeatureSpec;
import com.performancemeter.ml.OnnxModelService;
import com.performancemeter.ml.OnnxModelService.Variant;
import com.performancemeter.ml.Predictor;
import com.performancemeter.ml.ShapleyExplainer;
import com.performancemeter.ml.StrategyMapPropagator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Previsione a 12 mesi degli esiti finanziari (EBITDA margin, ROS, crescita ricavi) con intervallo P10-P90,
 * spiegazione per driver (Shapley esatto per gruppi), simulatore What-If e ranking delle leve.
 */
@Service
public class ForecastService {

    public static final String DISCLAIMER = "Modello addestrato su un panel SINTETICO calibrato sui benchmark e sulla "
            + "strategy map della tesi: indica direzione e ordine di grandezza degli effetti, non è una stima "
            + "econometrica sull'azienda. Va ricalibrato man mano che si accumulano dati reali.";

    /** Gruppi di feature su cui il management non agisce direttamente (esclusi dal ranking delle leve). */
    private static final Set<String> NON_CONTROLLABLE_GROUPS = Set.of("finanza", "contesto", "investimenti");
    private static final String TARGET_EBITDA = "ebitda_margin_next";
    private static final String TARGET_ROS = "ros_next";
    private static final String TARGET_GROWTH = "revenue_growth_next";

    /** Vettore di input del modello con la provenienza di ogni valore. */
    public record FeatureVector(Period asOf, LinkedHashMap<String, Double> values, Map<String, String> kpiOf,
                                Map<String, Double> kpiValue, Set<String> imputed, Set<String> outOfRange) {
        float[] toArray(List<String> order) {
            float[] a = new float[order.size()];
            for (int i = 0; i < a.length; i++) a[i] = values.get(order.get(i)).floatValue();
            return a;
        }
    }

    private final OnnxModelService models;
    private final ScorecardService scorecards;
    private final KpiCatalog catalog;
    private final Map<String, FeatureSpec> specs = new HashMap<>();

    public ForecastService(OnnxModelService models, ScorecardService scorecards, KpiCatalog catalog) {
        this.models = models;
        this.scorecards = scorecards;
        this.catalog = catalog;
        models.causalMap().features().forEach(f -> specs.put(f.name(), f));
    }

    // ------------------------------------------------------------------ vettore di input

    public FeatureVector features(CompanyDataset ds, Period asOf) {
        LinkedHashMap<String, Double> values = new LinkedHashMap<>();
        Map<String, String> kpiOf = new HashMap<>();
        Map<String, Double> kpiValue = new HashMap<>();
        java.util.HashSet<String> imputed = new java.util.HashSet<>();
        java.util.HashSet<String> outOfRange = new java.util.HashSet<>();
        Map<String, Double> reference = models.card().referenceProfile();

        for (String f : models.features()) {
            Double v = null;
            if ("market_growth".equals(f)) {
                v = ds.company().getMarketGrowth();
            } else if ("digital_investment_intensity_lag1".equals(f)) {
                Optional<CompanyDataset.ValueAt> cur = ds.latest("DIG_INV_INT", asOf);
                Optional<CompanyDataset.ValueAt> prev = cur.flatMap(c -> ds.previous("DIG_INV_INT", c.period()));
                if (prev.isEmpty() && cur.isPresent()) {
                    prev = previousAnyLength(ds, "DIG_INV_INT", cur.get().period());
                }
                if (prev.isPresent()) {
                    v = prev.get().value().value() / 100.0;
                    kpiOf.put(f, "DIG_INV_INT");
                    kpiValue.put(f, prev.get().value().value());
                }
            } else {
                Optional<KpiDefinition> d = catalog.byFeature(f);
                if (d.isPresent()) {
                    Optional<CompanyDataset.ValueAt> at = ds.latest(d.get().code(), asOf);
                    if (at.isPresent()) {
                        double scale = d.get().featureScale() == null ? 1.0 : d.get().featureScale();
                        v = at.get().value().value() / scale;
                        kpiValue.put(f, at.get().value().value());
                    }
                    kpiOf.put(f, d.get().code());
                }
            }
            if (v == null) {
                v = reference.get(f);
                imputed.add(f);
            }
            FeatureSpec s = specs.get(f);
            if (v < s.min() || v > s.max()) {
                outOfRange.add(f);
                v = Math.max(s.min(), Math.min(s.max(), v));
            }
            values.put(f, v);
        }
        return new FeatureVector(asOf, values, kpiOf, kpiValue, imputed, outOfRange);
    }

    private static Optional<CompanyDataset.ValueAt> previousAnyLength(CompanyDataset ds, String code, Period before) {
        for (Period p : ds.periods().headSet(before, false).descendingSet()) {
            var v = ds.computeAt(p).get(code);
            if (v != null && v.present()) return Optional.of(new CompanyDataset.ValueAt(p, v));
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------ previsione

    @Transactional(readOnly = true)
    public ForecastDto forecast(Long companyId, String asOf) {
        CompanyDataset ds = scorecards.dataset(companyId);
        Period at = ds.resolveAsOf(asOf);
        FeatureVector fv = features(ds, at);
        List<String> order = models.features();
        float[] x = fv.toArray(order);
        float[] ref = referenceArray(order);
        List<String> groups = order.stream().map(f -> specs.get(f).group()).toList();

        List<TargetForecastDto> out = new ArrayList<>();
        for (var t : models.causalMap().targets()) {
            Predictor point = models.predictor(t.name(), Variant.POINT);
            double[] iv = interval(t.name(), x);
            ShapleyExplainer.Explanation e = ShapleyExplainer.explain(point, ref, x, groups);
            out.add(new TargetForecastDto(t.name(), t.label(), currentOf(ds, at, t.name()), pct(e.value()),
                    pct(Math.min(iv[0], e.value())), pct(Math.max(iv[1], e.value())), pct(e.baselineValue()),
                    contributions(e.contributions())));
        }
        return new ForecastDto(companyId, at.key(), 12, models.card().modelVersion(), out, inputs(fv),
                warnings(fv), DISCLAIMER);
    }

    private double[] interval(String target, float[] x) {
        double q = models.conformalOffset(target);
        double lo = models.predictor(target, Variant.P10).predict(new float[][]{x})[0] - q;
        double hi = models.predictor(target, Variant.P90).predict(new float[][]{x})[0] + q;
        return new double[]{Math.min(lo, hi), Math.max(lo, hi)};
    }

    private Double currentOf(CompanyDataset ds, Period at, String target) {
        String code = switch (target) {
            case TARGET_EBITDA -> "EBITDA_M";
            case TARGET_ROS -> "ROS";
            case TARGET_GROWTH -> "REV_G";
            default -> null;
        };
        return code == null ? null : ds.latest(code, at).map(v -> round2(v.value().value())).orElse(null);
    }

    // ------------------------------------------------------------------ What-If

    @Transactional(readOnly = true)
    public WhatIfDto whatIf(Long companyId, WhatIfRequest req) {
        long t0 = System.nanoTime();
        CompanyDataset ds = scorecards.dataset(companyId);
        Period at = ds.resolveAsOf(req.asOf());
        FeatureVector fv = features(ds, at);
        boolean propagate = req.propagate() == null || req.propagate();

        Map<String, Double> overrides = new LinkedHashMap<>();
        req.changes().forEach((key, value) -> {
            if (specs.containsKey(key)) {
                overrides.put(key, value);
            } else {
                KpiDefinition d = catalog.find(key).orElseThrow(() ->
                        new IllegalArgumentException("Driver sconosciuto: " + key + " (usare un codice KPI o una feature del modello)"));
                if (d.feature() == null) {
                    throw new IllegalArgumentException("Il KPI " + key + " non è un driver del modello predittivo");
                }
                double scale = d.featureScale() == null ? 1.0 : d.featureScale();
                overrides.put(d.feature(), value / scale);
            }
        });
        Map<String, Double> base = fv.values();
        Map<String, Double> scenario = propagate
                ? StrategyMapPropagator.propagate(models.causalMap(), base, overrides)
                : applyOverrides(base, overrides);

        List<String> order = models.features();
        float[] x0 = fv.toArray(order);
        float[] x1 = new float[order.size()];
        for (int i = 0; i < x1.length; i++) x1[i] = scenario.get(order.get(i)).floatValue();
        List<String> groups = order.stream().map(f -> specs.get(f).group()).toList();

        List<TargetDeltaDto> targets = new ArrayList<>();
        for (var t : models.causalMap().targets()) {
            ShapleyExplainer.Explanation e = ShapleyExplainer.explain(models.predictor(t.name(), Variant.POINT), x0, x1, groups);
            double[] iv = interval(t.name(), x1);
            targets.add(new TargetDeltaDto(t.name(), t.label(), pct(e.baselineValue()), pct(e.value()),
                    pct(e.value() - e.baselineValue()), pct(Math.min(iv[0], e.value())), pct(Math.max(iv[1], e.value())),
                    contributions(e.contributions())));
        }

        List<ChangedDriverDto> changed = new ArrayList<>();
        for (String f : order) {
            double a = base.get(f), b = scenario.get(f);
            if (Math.abs(a - b) < 1e-9) continue;
            String code = fv.kpiOf().get(f);
            KpiDefinition d = code == null ? null : catalog.get(code);
            double scale = d == null || d.featureScale() == null ? 1.0 : d.featureScale();
            changed.add(new ChangedDriverDto(f, specs.get(f).label(), code, d == null ? null : d.unit(),
                    round2(a * scale), round2(b * scale), !overrides.containsKey(f)));
        }
        return new WhatIfDto(companyId, at.key(), propagate, changed, targets, (System.nanoTime() - t0) / 1000);
    }

    private static Map<String, Double> applyOverrides(Map<String, Double> base, Map<String, Double> overrides) {
        Map<String, Double> m = new LinkedHashMap<>(base);
        m.putAll(overrides);
        return m;
    }

    // ------------------------------------------------------------------ leve

    /** Per ogni KPI-driver sotto target: impatto previsto a 12 mesi se raggiungesse il target (con propagazione). */
    @Transactional(readOnly = true)
    public List<LeverDto> levers(Long companyId, String asOf) {
        CompanyDataset ds = scorecards.dataset(companyId);
        return levers(ds, ds.resolveAsOf(asOf));
    }

    public List<LeverDto> levers(CompanyDataset ds, Period at) {
        FeatureVector fv = features(ds, at);
        List<String> order = models.features();
        List<String> targets = List.of(TARGET_EBITDA, TARGET_ROS, TARGET_GROWTH);

        record Candidate(KpiDefinition d, KpiConfig k, String feature, double from, double to) {
        }
        List<Candidate> cands = new ArrayList<>();
        for (String f : order) {
            if (NON_CONTROLLABLE_GROUPS.contains(specs.get(f).group())) continue;
            Optional<KpiDefinition> d = catalog.byFeature(f);
            if (d.isEmpty()) continue;
            Optional<KpiConfig> k = ds.config(d.get().code());
            if (k.isEmpty() || !k.get().isActive() || k.get().getTarget() == null) continue;
            double scale = d.get().featureScale() == null ? 1.0 : d.get().featureScale();
            double cur = fv.values().get(f) * scale;
            double tgt = k.get().getTarget();
            boolean achieved = d.get().direction() == com.performancemeter.domain.Enums.Direction.HIGHER ? cur >= tgt : cur <= tgt;
            if (achieved) continue;
            cands.add(new Candidate(d.get(), k.get(), f, cur, tgt));
        }
        if (cands.isEmpty()) return List.of();

        float[][] rows = new float[cands.size() + 1][];
        rows[0] = fv.toArray(order);
        for (int i = 0; i < cands.size(); i++) {
            Candidate c = cands.get(i);
            double scale = c.d().featureScale() == null ? 1.0 : c.d().featureScale();
            Map<String, Double> sc = StrategyMapPropagator.propagate(models.causalMap(), fv.values(),
                    Map.of(c.feature(), c.to() / scale));
            float[] r = new float[order.size()];
            for (int j = 0; j < r.length; j++) r[j] = sc.get(order.get(j)).floatValue();
            rows[i + 1] = r;
        }
        Map<String, double[]> preds = new HashMap<>();
        for (String t : targets) preds.put(t, models.predictor(t, Variant.POINT).predict(rows));

        List<LeverDto> out = new ArrayList<>();
        for (int i = 0; i < cands.size(); i++) {
            Candidate c = cands.get(i);
            out.add(new LeverDto(c.d().code(), c.d().name(), c.d().perspective(), c.feature(), round2(c.from()),
                    c.to(), c.d().unit(),
                    pct(preds.get(TARGET_EBITDA)[i + 1] - preds.get(TARGET_EBITDA)[0]),
                    pct(preds.get(TARGET_ROS)[i + 1] - preds.get(TARGET_ROS)[0]),
                    pct(preds.get(TARGET_GROWTH)[i + 1] - preds.get(TARGET_GROWTH)[0]),
                    fv.imputed().contains(c.feature())));
        }
        out.sort(Comparator.comparingDouble(LeverDto::deltaEbitdaPp).reversed());
        return out;
    }

    // ------------------------------------------------------------------ utilità

    private float[] referenceArray(List<String> order) {
        float[] a = new float[order.size()];
        for (int i = 0; i < a.length; i++) a[i] = models.card().referenceProfile().get(order.get(i)).floatValue();
        return a;
    }

    private List<DriverContributionDto> contributions(Map<String, Double> phi) {
        return phi.entrySet().stream()
                .map(e -> new DriverContributionDto(e.getKey(),
                        models.causalMap().groups().getOrDefault(e.getKey(), e.getKey()), pct(e.getValue())))
                .sorted(Comparator.comparingDouble((DriverContributionDto c) -> Math.abs(c.contributionPp())).reversed())
                .toList();
    }

    private List<FeatureValueDto> inputs(FeatureVector fv) {
        List<FeatureValueDto> out = new ArrayList<>();
        fv.values().forEach((f, v) -> {
            FeatureSpec s = specs.get(f);
            String code = fv.kpiOf().get(f);
            KpiDefinition d = code == null ? null : catalog.get(code);
            double scale = d == null || d.featureScale() == null ? 1.0 : d.featureScale();
            boolean controllable = d != null && !NON_CONTROLLABLE_GROUPS.contains(s.group()) || "investimenti".equals(s.group()) && !f.endsWith("_lag1");
            out.add(new FeatureValueDto(f, s.label(), s.group(), s.perspective(), code, d == null ? null : d.unit(),
                    fv.kpiValue().get(f) == null ? null : round2(fv.kpiValue().get(f)),
                    Math.round(v * 10000.0) / 10000.0, round2(v * scale), round2(s.min() * scale), round2(s.max() * scale),
                    fv.imputed().contains(f), fv.outOfRange().contains(f), controllable && d != null));
        });
        return out;
    }

    private List<String> warnings(FeatureVector fv) {
        List<String> w = new ArrayList<>();
        if (!fv.imputed().isEmpty()) {
            w.add("Driver senza dato, sostituiti con il valore mediano di riferimento: "
                    + String.join(", ", fv.imputed().stream().map(f -> specs.get(f).label()).sorted().toList()));
        }
        if (!fv.outOfRange().isEmpty()) {
            w.add("Driver fuori dal range di addestramento (valori limitati agli estremi): "
                    + String.join(", ", fv.outOfRange().stream().map(f -> specs.get(f).label()).sorted().toList()));
        }
        return w;
    }

    static double pct(double fraction) {
        return Math.round(fraction * 100.0 * 100.0) / 100.0;
    }

    static Double round2(Double v) {
        return v == null ? null : Math.round(v * 100.0) / 100.0;
    }
}
