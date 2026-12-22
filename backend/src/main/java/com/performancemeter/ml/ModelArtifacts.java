package com.performancemeter.ml;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/** Strutture dei file prodotti dalla pipeline Python (ml/models/model_card.json e causal_map.json). */
public final class ModelArtifacts {

    private ModelArtifacts() {
    }

    public record FeatureSpec(String name, String group, String perspective, double min, double max, String label) {
    }

    public record TargetSpec(String name, String label) {
    }

    public record Edge(String from, String to, double coef, @JsonProperty("pivot_from") double pivotFrom, String note) {
    }

    public record CausalMap(String version, List<FeatureSpec> features, Map<String, String> groups,
                            List<TargetSpec> targets, List<Edge> edges,
                            @JsonProperty("topological_order") List<String> topologicalOrder) {
    }

    public record IntervalSpec(String method, double nominal, @JsonProperty("conformal_offset") double conformalOffset) {
    }

    public record TargetCard(Map<String, String> files,
                             @JsonProperty("point_model") String pointModel,
                             IntervalSpec interval,
                             @JsonProperty("metrics_group_holdout") Map<String, Object> metricsGroupHoldout,
                             @JsonProperty("metrics_temporal_holdout") Map<String, Double> metricsTemporalHoldout,
                             @JsonProperty("onnx_parity_max_abs_diff") double onnxParity,
                             @JsonProperty("feature_importance") Map<String, Double> featureImportance) {
    }

    public record ModelCard(@JsonProperty("model_version") String modelVersion,
                            @JsonProperty("created_at") String createdAt,
                            String algorithm,
                            @JsonProperty("training_data") String trainingData,
                            @JsonProperty("causal_map_version") String causalMapVersion,
                            List<String> features,
                            @JsonProperty("feature_groups") Map<String, String> featureGroups,
                            @JsonProperty("group_labels") Map<String, String> groupLabels,
                            @JsonProperty("reference_profile") Map<String, Double> referenceProfile,
                            @JsonProperty("n_rows") int nRows,
                            @JsonProperty("n_companies") int nCompanies,
                            Map<String, TargetCard> targets) {
    }
}
