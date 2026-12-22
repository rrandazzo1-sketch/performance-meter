package com.performancemeter.ml;

import com.performancemeter.ml.ModelArtifacts.CausalMap;
import com.performancemeter.ml.ModelArtifacts.Edge;
import com.performancemeter.ml.ModelArtifacts.FeatureSpec;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ExplainabilityTest {

    /** Modello lineare: f(x) = 2·x0 + 3·x1 − 1·x2 + 0.5·x3. */
    private static final Predictor LINEAR = rows -> {
        double[] out = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            out[i] = 2 * rows[i][0] + 3 * rows[i][1] - rows[i][2] + 0.5 * rows[i][3];
        }
        return out;
    };

    @Test
    void shapleyOnLinearModelEqualsCoefTimesDelta() {
        float[] base = {0, 0, 0, 0};
        float[] x = {1, 2, 3, 4};
        // gruppi: A = {x0, x1}, B = {x2}, C = {x3}
        var e = ShapleyExplainer.explain(LINEAR, base, x, List.of("A", "A", "B", "C"));
        assertThat(e.contributions().get("A")).isCloseTo(2 * 1 + 3 * 2, within(1e-6));
        assertThat(e.contributions().get("B")).isCloseTo(-3, within(1e-6));
        assertThat(e.contributions().get("C")).isCloseTo(2, within(1e-6));
        double sum = e.contributions().values().stream().mapToDouble(Double::doubleValue).sum();
        assertThat(e.baselineValue() + sum).isCloseTo(e.value(), within(1e-6)); // efficienza
    }

    @Test
    void shapleyEfficiencyOnNonLinearModelAndInactiveGroupsSkipped() {
        Predictor nonLinear = rows -> {
            double[] out = new double[rows.length];
            for (int i = 0; i < rows.length; i++) out[i] = rows[i][0] * rows[i][1] + Math.max(0, rows[i][2]);
            return out;
        };
        float[] base = {1, 1, 0};
        float[] x = {2, 3, 1};
        var e = ShapleyExplainer.explain(nonLinear, base, x, List.of("A", "B", "C"));
        double sum = e.contributions().values().stream().mapToDouble(Double::doubleValue).sum();
        assertThat(e.value() - e.baselineValue()).isCloseTo(sum, within(1e-6));
        // interazione x0·x1 divisa in parti uguali tra A e B: A = 0.5·(1·1) + 0.5·(1·3) = 2, B = 0.5·(1·2)+0.5·(2·2)... verifica simmetria
        assertThat(e.contributions().get("A") + e.contributions().get("B")).isCloseTo(6 - 1, within(1e-6));

        var none = ShapleyExplainer.explain(nonLinear, base, new float[]{2, 1, 0}, List.of("A", "B", "C"));
        assertThat(none.contributions()).containsOnlyKeys("A");
    }

    @Test
    void strategyMapPropagatesDeltasDownstreamWithoutOverwritingOverrides() {
        CausalMap map = new CausalMap("t",
                List.of(new FeatureSpec("a", "g", "P", 0, 1, "A"), new FeatureSpec("b", "g", "P", 0, 1, "B"),
                        new FeatureSpec("c", "g", "P", 0, 1, "C")),
                Map.of("g", "G"), List.of(),
                List.of(new Edge("a", "b", 0.5, 0.0, null), new Edge("b", "c", -0.4, 0.0, null)),
                List.of("a", "b", "c"));
        Map<String, Double> base = Map.of("a", 0.2, "b", 0.4, "c", 0.5);

        Map<String, Double> s = StrategyMapPropagator.propagate(map, base, Map.of("a", 0.6));
        assertThat(s.get("a")).isCloseTo(0.6, within(1e-12));
        assertThat(s.get("b")).isCloseTo(0.4 + 0.5 * 0.4, within(1e-12));
        assertThat(s.get("c")).isCloseTo(0.5 - 0.4 * 0.2, within(1e-12));

        Map<String, Double> pinned = StrategyMapPropagator.propagate(map, base, Map.of("a", 0.6, "b", 0.3));
        assertThat(pinned.get("b")).isEqualTo(0.3);
        assertThat(pinned.get("c")).isCloseTo(0.5 - 0.4 * (0.3 - 0.4), within(1e-12));

        Map<String, Double> clipped = StrategyMapPropagator.propagate(map, base, Map.of("a", 1.0, "b", 1.0));
        assertThat(clipped.get("c")).isGreaterThanOrEqualTo(0.0);
    }
}
