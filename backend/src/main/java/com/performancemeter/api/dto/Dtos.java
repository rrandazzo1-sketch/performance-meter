package com.performancemeter.api.dto;

import com.performancemeter.domain.Enums.DataQuality;
import com.performancemeter.domain.Enums.Direction;
import com.performancemeter.domain.Enums.KpiKind;
import com.performancemeter.domain.Enums.Perspective;
import com.performancemeter.domain.Enums.Status;
import com.performancemeter.engine.ScoringEngine.Trend;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/** Contratti dell'API REST v1 (DTO immutabili con validazione). */
public final class Dtos {

    private Dtos() {
    }

    public static final String PERIOD_REGEX = "^\\d{4}(-H[12]|-Q[1-4]|-(0[1-9]|1[0-2]))?$";

    // ---------- Aziende e configurazione ----------

    public record CompanyDto(Long id, String name, String sector, String templateCode, double marketGrowth,
                             Map<Perspective, Double> perspectiveWeights, boolean demo, OffsetDateTime createdAt) {
    }

    public record CreateCompanyRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 200) String sector,
            @NotBlank @Schema(example = "generic-manufacturing") String templateCode,
            @DecimalMin("-0.3") @DecimalMax("0.3") @Schema(description = "Crescita attesa del mercato (frazione)", example = "0.03") Double marketGrowth) {
    }

    public record UpdateCompanyRequest(
            @Size(max = 200) String name,
            @Size(max = 200) String sector,
            @DecimalMin("-0.3") @DecimalMax("0.3") Double marketGrowth,
            Map<Perspective, @DecimalMin("0") @DecimalMax("1") Double> perspectiveWeights) {
    }

    public record TemplateDto(String code, String name, String sector, String description, String source,
                              Map<Perspective, Double> perspectiveWeights, int kpiCount) {
    }

    public record KpiConfigDto(String kpiCode, String name, Perspective perspective, String unit, Direction direction,
                               boolean active, Double target, Double targetMax, double greenFrom, double yellowFrom,
                               double weight, String owner, String note) {
    }

    public record KpiConfigUpdate(
            @NotBlank String kpiCode,
            Boolean active,
            Double target,
            Double targetMax,
            @DecimalMin("0.0") @DecimalMax("1.5") Double greenFrom,
            @DecimalMin("0.0") @DecimalMax("1.5") Double yellowFrom,
            @Positive Double weight,
            @Size(max = 120) String owner) {
    }

    // ---------- Scorecard ----------

    public record KpiResultDto(String code, String name, Perspective perspective, String unit, Direction direction,
                               KpiKind kind, Double value, String period, DataQuality quality, String note,
                               Double previousValue, String previousPeriod, Double target, Double targetMax,
                               Double achievement, Status status, String statusReason, Trend trend, String owner,
                               String formula, String thesisRef) {
    }

    public record PerspectiveScoreDto(Perspective perspective, String label, double weight, Double score,
                                      Map<Status, Long> statusCounts, List<KpiResultDto> kpis) {
    }

    public record ScorecardDto(Long companyId, String companyName, String asOf, Double overallScore,
                               double dataCoverage, Map<Status, Long> statusCounts,
                               List<PerspectiveScoreDto> perspectives, List<String> availablePeriods,
                               String scoringNote) {
    }

    public record HistoryPointDto(String period, Double value, DataQuality quality, Double achievement, Status status) {
    }

    public record KpiHistoryDto(String code, String name, String unit, Double target, List<HistoryPointDto> points) {
    }

    // ---------- Import ----------

    public record ImportRowDto(
            @NotBlank @Pattern(regexp = PERIOD_REGEX) String period,
            @NotBlank @Schema(description = "Codice KPI, componente (es. crm_active_users) o campo di bilancio con prefisso fin. (es. fin.revenue)") String code,
            @NotNull Double value,
            DataQuality quality,
            @Size(max = 200) String source,
            @Size(max = 1000) String note) {
    }

    public record ImportJsonRequest(@NotEmpty List<@Valid ImportRowDto> rows) {
    }

    public record RowError(int row, String message) {
    }

    public record ImportReportDto(Long importId, String status, int rowsTotal, int rowsOk, int rowsError,
                                  List<RowError> errors, boolean dryRun) {
    }

    public record ImportSummaryDto(Long id, String filename, String format, int rowsTotal, int rowsOk, int rowsError,
                                   String status, OffsetDateTime createdAt) {
    }

    public enum SurveyType { NPS_0_10, LIKERT_1_5 }

    public record SurveyRequest(@NotBlank @Pattern(regexp = PERIOD_REGEX) String period,
                                @NotNull SurveyType type,
                                @NotEmpty List<@NotNull Double> responses) {
    }

    public record SurveyResultDto(String period, SurveyType type, int responses, Double nps, boolean npsIsProxy,
                                  Double csat, Double promotersPct, Double detractorsPct) {
    }

    // ---------- Previsione, What-If, spiegazioni ----------

    public record FeatureValueDto(String feature, String label, String group, String perspective, String kpiCode,
                                  String unit, Double kpiValue, double modelValue, double valueInKpiUnits,
                                  double minInKpiUnits, double maxInKpiUnits, boolean imputed, boolean outOfRange,
                                  boolean controllable) {
    }

    public record DriverContributionDto(String group, String label, double contributionPp) {
    }

    public record TargetForecastDto(String target, String label, Double currentPct, double predictedPct,
                                    double p10Pct, double p90Pct, double referencePct,
                                    List<DriverContributionDto> drivers) {
    }

    public record ForecastDto(Long companyId, String asOf, int horizonMonths, String modelVersion,
                              List<TargetForecastDto> targets, List<FeatureValueDto> inputs,
                              List<String> warnings, String disclaimer) {
    }

    public record WhatIfRequest(
            @Pattern(regexp = PERIOD_REGEX) String asOf,
            @NotEmpty @Schema(description = "Modifiche ai driver: codice KPI (in unità del KPI, es. CRM_ADOPT=85) o nome feature del modello", example = "{\"CRM_ADOPT\": 85, \"SYS_INT\": 80}") Map<String, @NotNull Double> changes,
            @Schema(description = "Propaga l'effetto lungo la strategy map (default true)") Boolean propagate) {
    }

    public record ChangedDriverDto(String feature, String label, String kpiCode, String unit, Double from, Double to,
                                   boolean propagated) {
    }

    public record TargetDeltaDto(String target, String label, double baselinePct, double scenarioPct, double deltaPp,
                                 double scenarioP10Pct, double scenarioP90Pct, List<DriverContributionDto> drivers) {
    }

    public record WhatIfDto(Long companyId, String asOf, boolean propagated, List<ChangedDriverDto> changedDrivers,
                            List<TargetDeltaDto> targets, long computeMicros) {
    }

    public record LeverDto(String kpiCode, String kpiName, Perspective perspective, String feature, Double currentValue,
                           Double targetValue, String unit, double deltaEbitdaPp, double deltaRosPp,
                           double deltaGrowthPp, boolean currentImputed) {
    }

    public record RecommendationDto(int rank, String severity, List<String> kpiCodes, Perspective perspective,
                                    String title, String description, int phase, String phaseLabel, String effort,
                                    double priority, LeverDto expectedImpact, List<String> upstreamDrivers,
                                    String thesisRef) {
    }

    public record RecommendationsDto(Long companyId, String asOf, List<RecommendationDto> items, String method) {
    }
}
