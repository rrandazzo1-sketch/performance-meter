package com.performancemeter.ml;

import com.performancemeter.ml.ModelArtifacts.CausalMap;
import com.performancemeter.ml.ModelArtifacts.Edge;
import com.performancemeter.ml.ModelArtifacts.FeatureSpec;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Propagazione di uno scenario lungo la strategy map (L&G → Processi → Cliente), su un orizzonte di un anno:
 * per ogni nodo in ordine topologico, Δnodo += Σ coef × Δgenitore. I nodi impostati esplicitamente
 * dall'utente non vengono sovrascritti. Coefficienti condivisi con il generatore sintetico (causal_map.json).
 */
public final class StrategyMapPropagator {

    private StrategyMapPropagator() {
    }

    public static Map<String, Double> propagate(CausalMap map, Map<String, Double> base, Map<String, Double> overrides) {
        Map<String, Double> delta = new HashMap<>();
        overrides.forEach((k, v) -> delta.put(k, v - base.getOrDefault(k, v)));
        Set<String> fixed = overrides.keySet();
        Map<String, List<Edge>> parents = new HashMap<>();
        for (Edge e : map.edges()) {
            parents.computeIfAbsent(e.to(), k -> new java.util.ArrayList<>()).add(e);
        }
        for (String node : map.topologicalOrder()) {
            if (fixed.contains(node)) continue;
            double d = 0;
            for (Edge e : parents.getOrDefault(node, List.of())) {
                d += e.coef() * delta.getOrDefault(e.from(), 0.0);
            }
            if (d != 0) delta.put(node, d);
        }
        Map<String, FeatureSpec> spec = new HashMap<>();
        map.features().forEach(f -> spec.put(f.name(), f));
        Map<String, Double> out = new LinkedHashMap<>(base);
        delta.forEach((k, d) -> {
            double v = base.getOrDefault(k, 0.0) + d;
            FeatureSpec s = spec.get(k);
            if (s != null) v = Math.max(s.min(), Math.min(s.max(), v));
            out.put(k, v);
        });
        return out;
    }
}
