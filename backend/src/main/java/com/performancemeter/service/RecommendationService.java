package com.performancemeter.service;

import com.performancemeter.api.dto.Dtos.KpiResultDto;
import com.performancemeter.api.dto.Dtos.LeverDto;
import com.performancemeter.api.dto.Dtos.RecommendationDto;
import com.performancemeter.api.dto.Dtos.RecommendationsDto;
import com.performancemeter.catalog.KpiCatalog;
import com.performancemeter.catalog.KpiDefinition;
import com.performancemeter.catalog.Playbook;
import com.performancemeter.catalog.Playbook.Action;
import com.performancemeter.domain.Enums.DataQuality;
import com.performancemeter.domain.Enums.Perspective;
import com.performancemeter.domain.Enums.Status;
import com.performancemeter.engine.Period;
import com.performancemeter.ml.ModelArtifacts.Edge;
import com.performancemeter.ml.OnnxModelService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Motore di raccomandazioni trasparente (regole, non LLM).
 * <ol>
 *   <li>KPI rossi/gialli → azioni del playbook (tesi), priorità = gap × leva causale della prospettiva × severità
 *       + impatto previsto dal modello se il KPI è un driver (leve);</li>
 *   <li>KPI senza dato o stimati → "istituire la misurazione" (fase 1 della roadmap: baseline per tutti i KPI);</li>
 *   <li>per ogni KPI si indicano i driver a monte nella strategy map, così il management agisce sulle cause.</li>
 * </ol>
 */
@Service
public class RecommendationService {

    public static final String METHOD = "Priorità = (1 − achievement) × leva causale della prospettiva "
            + "(L&G 1.3, Processi 1.2, Cliente 1.1, Finanza 1.0) × severità (rosso 1.5, giallo 1.0) × peso KPI "
            + "+ 0.1 × impatto previsto su EBITDA margin (pp). Le azioni provengono dalla roadmap e dalle linee guida della tesi.";

    private final ScorecardService scorecards;
    private final ForecastService forecasts;
    private final Playbook playbook;
    private final KpiCatalog catalog;
    private final OnnxModelService models;

    public RecommendationService(ScorecardService scorecards, ForecastService forecasts, Playbook playbook,
                                 KpiCatalog catalog, OnnxModelService models) {
        this.scorecards = scorecards;
        this.forecasts = forecasts;
        this.playbook = playbook;
        this.catalog = catalog;
        this.models = models;
    }

    private record Draft(String severity, List<String> kpis, Perspective perspective, Action action, double priority,
                         LeverDto lever, List<String> upstream) {
    }

    @Transactional(readOnly = true)
    public RecommendationsDto recommendations(Long companyId, String asOf, int limit) {
        CompanyDataset ds = scorecards.dataset(companyId);
        Period at = ds.resolveAsOf(asOf);
        List<KpiResultDto> kpis = scorecards.evaluateAll(ds, at);
        Map<String, LeverDto> levers = forecasts.levers(ds, at).stream()
                .collect(Collectors.toMap(LeverDto::kpiCode, Function.identity()));

        List<Draft> drafts = new ArrayList<>();
        for (KpiResultDto k : kpis) {
            if (k.status() != Status.RED && k.status() != Status.YELLOW) continue;
            List<Action> actions = playbook.actionsFor(k.code());
            if (actions.isEmpty()) continue;
            double gap = 1.0 - Math.min(1.0, k.achievement() == null ? 0.0 : k.achievement());
            double weight = ds.config(k.code()).map(c -> c.getWeight()).orElse(1.0);
            double severity = k.status() == Status.RED ? 1.5 : 1.0;
            LeverDto lever = levers.get(k.code());
            double impact = lever == null ? 0.0 : Math.max(0.0, lever.deltaEbitdaPp());
            double priority = gap * k.perspective().causalLeverage() * severity * weight + 0.1 * impact;
            drafts.add(new Draft(k.status().name(), List.of(k.code()), k.perspective(), actions.get(0), priority,
                    lever, upstream(k.code())));
        }

        // lacune di misurazione per prospettiva (fase 1 della roadmap: baseline di tutti i KPI)
        Map<Perspective, List<String>> gaps = new EnumMap<>(Perspective.class);
        for (KpiResultDto k : kpis) {
            boolean weak = k.status() == Status.NO_DATA
                    || k.quality() == DataQuality.ESTIMATED || k.quality() == DataQuality.PROSPECTIVE;
            if (weak) gaps.computeIfAbsent(k.perspective(), p -> new ArrayList<>()).add(k.code());
        }
        gaps.forEach((p, codes) -> {
            String names = codes.stream().map(c -> catalog.get(c).name()).collect(Collectors.joining(", "));
            Action a = new Action("Istituire la misurazione sistematica — " + p.label(),
                    "KPI senza dato o basati su stime: " + names + ". Definire la fonte dati, il responsabile e la "
                            + "frequenza di rilevazione, e registrare la baseline. Senza baseline il KPI non può guidare le decisioni "
                            + "(nella tesi scrap, lead time e formazione erano stimati e non tracciati).",
                    1, "BASSO", "§4.6 (fase 1), §3.4");
            drafts.add(new Draft("DATA_GAP", codes, p, a, 0.15 * codes.size() * p.causalLeverage(), null, List.of()));
        });

        drafts.sort(Comparator.comparingDouble(Draft::priority).reversed());
        List<RecommendationDto> items = new ArrayList<>();
        int rank = 1;
        for (Draft d : drafts) {
            if (items.size() >= limit) break;
            items.add(new RecommendationDto(rank++, d.severity(), d.kpis(), d.perspective(), d.action().title(),
                    d.action().description(), d.action().phase(), playbook.phaseLabel(d.action().phase()),
                    d.action().effort(), Math.round(d.priority() * 1000.0) / 1000.0, d.lever(), d.upstream(),
                    d.action().thesisRef()));
        }
        return new RecommendationsDto(companyId, at.key(), items, METHOD);
    }

    /** KPI a monte nella strategy map (genitori diretti del driver associato al KPI). */
    List<String> upstream(String kpiCode) {
        KpiDefinition d = catalog.get(kpiCode);
        if (d.feature() == null) return List.of();
        Set<String> out = new LinkedHashSet<>();
        for (Edge e : models.causalMap().edges()) {
            if (e.to().equals(d.feature())) {
                catalog.byFeature(e.from()).ifPresent(u -> out.add(u.code()));
            }
        }
        return List.copyOf(out);
    }
}
