package com.performancemeter.api;

import com.performancemeter.api.dto.Dtos;
import com.performancemeter.api.dto.Dtos.ForecastDto;
import com.performancemeter.api.dto.Dtos.KpiHistoryDto;
import com.performancemeter.api.dto.Dtos.LeverDto;
import com.performancemeter.api.dto.Dtos.RecommendationsDto;
import com.performancemeter.api.dto.Dtos.ScorecardDto;
import com.performancemeter.api.dto.Dtos.WhatIfDto;
import com.performancemeter.api.dto.Dtos.WhatIfRequest;
import com.performancemeter.engine.DuPontEngine;
import com.performancemeter.ml.ModelArtifacts.ModelCard;
import com.performancemeter.ml.OnnxModelService;
import com.performancemeter.service.ForecastService;
import com.performancemeter.service.RecommendationService;
import com.performancemeter.service.ScorecardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Validated
@RequestMapping("/api/v1")
@Tag(name = "Analisi, previsione e raccomandazioni")
public class AnalyticsController {

    private final ScorecardService scorecards;
    private final ForecastService forecasts;
    private final RecommendationService recommendations;
    private final OnnxModelService models;

    public AnalyticsController(ScorecardService scorecards, ForecastService forecasts,
                               RecommendationService recommendations, OnnxModelService models) {
        this.scorecards = scorecards;
        this.forecasts = forecasts;
        this.recommendations = recommendations;
        this.models = models;
    }

    @GetMapping("/companies/{id}/scorecard")
    @Operation(summary = "Digital Balanced Scorecard one-page: KPI, semafori e punteggi per prospettiva",
            description = "asOf: periodo di riferimento (default: il più recente). Per ogni KPI si usa l'ultimo valore disponibile fino ad asOf.")
    public ScorecardDto scorecard(@PathVariable Long id,
                                  @RequestParam(required = false) @Pattern(regexp = Dtos.PERIOD_REGEX) String asOf) {
        return scorecards.scorecard(id, asOf);
    }

    @GetMapping("/companies/{id}/kpis/{code}/history")
    @Operation(summary = "Serie storica di un KPI")
    public KpiHistoryDto history(@PathVariable Long id, @PathVariable String code) {
        return scorecards.history(id, code);
    }

    @GetMapping("/companies/{id}/dupont")
    @Operation(summary = "Analisi DuPont del ROE e scomposizione della variazione")
    public DuPontEngine.Result dupont(@PathVariable Long id,
                                      @RequestParam(required = false) @Pattern(regexp = Dtos.PERIOD_REGEX) String period) {
        return scorecards.dupont(id, period);
    }

    @GetMapping("/companies/{id}/forecast")
    @Operation(summary = "Previsione a 12 mesi (EBITDA margin, ROS, crescita) con intervallo P10-P90 e contributi dei driver")
    public ForecastDto forecast(@PathVariable Long id,
                                @RequestParam(required = false) @Pattern(regexp = Dtos.PERIOD_REGEX) String asOf) {
        return forecasts.forecast(id, asOf);
    }

    @PostMapping("/companies/{id}/what-if")
    @Operation(summary = "Simulatore What-If: modifica i driver, propaga lungo la strategy map, ricalcola la previsione")
    public WhatIfDto whatIf(@PathVariable Long id, @Valid @RequestBody WhatIfRequest req) {
        return forecasts.whatIf(id, req);
    }

    @GetMapping("/companies/{id}/levers")
    @Operation(summary = "Leve ordinate per impatto previsto se il KPI raggiungesse il target")
    public List<LeverDto> levers(@PathVariable Long id,
                                 @RequestParam(required = false) @Pattern(regexp = Dtos.PERIOD_REGEX) String asOf) {
        return forecasts.levers(id, asOf);
    }

    @GetMapping("/companies/{id}/recommendations")
    @Operation(summary = "Raccomandazioni manageriali prioritizzate (playbook della tesi + impatto previsto)")
    public RecommendationsDto recommendations(@PathVariable Long id,
                                              @RequestParam(required = false) @Pattern(regexp = Dtos.PERIOD_REGEX) String asOf,
                                              @RequestParam(defaultValue = "8") @Min(1) @Max(50) int limit) {
        return recommendations.recommendations(id, asOf, limit);
    }

    @GetMapping("/model")
    @Operation(summary = "Model card: versione, dati di addestramento, metriche di validazione")
    public ModelCard model() {
        return models.card();
    }
}
