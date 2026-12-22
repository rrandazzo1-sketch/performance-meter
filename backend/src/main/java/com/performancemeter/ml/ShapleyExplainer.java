package com.performancemeter.ml;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Valori di Shapley ESATTI per gruppi di feature (interventional, con un singolo punto di riferimento).
 * Spiega f(x) − f(baseline) come somma dei contributi dei gruppi di driver (proprietà di efficienza).
 * Considera solo i gruppi in cui x differisce dal riferimento: con k gruppi attivi servono 2^k inferenze,
 * eseguite in un unico batch ONNX (k ≤ 12 per costruzione: 10 gruppi nel modello).
 */
public final class ShapleyExplainer {

    public record Explanation(double baselineValue, double value, Map<String, Double> contributions) {
    }

    private ShapleyExplainer() {
    }

    /**
     * @param groupOf gruppo di ciascuna feature (stesso ordine di x)
     */
    public static Explanation explain(Predictor f, float[] baseline, float[] x, List<String> groupOf) {
        if (baseline.length != x.length || groupOf.size() != x.length) {
            throw new IllegalArgumentException("Dimensioni incoerenti");
        }
        List<String> active = new ArrayList<>();
        for (int i = 0; i < x.length; i++) {
            if (Float.compare(baseline[i], x[i]) != 0 && !active.contains(groupOf.get(i))) {
                active.add(groupOf.get(i));
            }
        }
        int k = active.size();
        if (k > 16) {
            throw new IllegalArgumentException("Troppi gruppi attivi per lo Shapley esatto: " + k);
        }
        int n = 1 << k;
        float[][] rows = new float[n][];
        for (int mask = 0; mask < n; mask++) {
            float[] r = baseline.clone();
            for (int i = 0; i < x.length; i++) {
                int g = active.indexOf(groupOf.get(i));
                if (g >= 0 && (mask & (1 << g)) != 0) {
                    r[i] = x[i];
                }
            }
            rows[mask] = r;
        }
        double[] v = f.predict(rows);

        double[] fact = new double[k + 1];
        fact[0] = 1;
        for (int i = 1; i <= k; i++) fact[i] = fact[i - 1] * i;

        Map<String, Double> phi = new LinkedHashMap<>();
        for (int g = 0; g < k; g++) {
            double sum = 0;
            int bit = 1 << g;
            for (int mask = 0; mask < n; mask++) {
                if ((mask & bit) != 0) continue;
                int s = Integer.bitCount(mask);
                double w = fact[s] * fact[k - s - 1] / fact[k];
                sum += w * (v[mask | bit] - v[mask]);
            }
            phi.put(active.get(g), sum);
        }
        return new Explanation(v[0], v[n - 1], phi);
    }
}
