package com.performancemeter.catalog;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** Catalogo dei KPI disponibili (resources/catalog/kpi-catalog.json). */
@Component
public class KpiCatalog {

    private record CatalogFile(List<KpiDefinition> kpis) {
    }

    private final Map<String, KpiDefinition> byCode = new LinkedHashMap<>();

    public KpiCatalog() {
        this(Json.classpath("catalog/kpi-catalog.json", CatalogFile.class).kpis());
    }

    KpiCatalog(List<KpiDefinition> defs) {
        defs.forEach(d -> byCode.put(d.code(), d));
    }

    public Collection<KpiDefinition> all() {
        return byCode.values();
    }

    public Optional<KpiDefinition> find(String code) {
        return Optional.ofNullable(byCode.get(code));
    }

    public KpiDefinition get(String code) {
        return find(code).orElseThrow(() -> new IllegalArgumentException("KPI sconosciuto: " + code));
    }

    /** Codici accettati in import come metriche: codici KPI + componenti grezzi + input ausiliari. */
    public Set<String> importableMetricCodes() {
        Set<String> codes = new TreeSet<>(byCode.keySet());
        for (KpiDefinition d : byCode.values()) {
            if (d.components() != null) {
                if (d.components().num() != null) codes.add(d.components().num());
                if (d.components().den() != null) codes.add(d.components().den());
            }
        }
        codes.addAll(List.of("oee_availability", "oee_performance", "oee_quality"));
        return codes;
    }

    /** KPI che alimentano una feature del modello predittivo. */
    public Optional<KpiDefinition> byFeature(String feature) {
        return byCode.values().stream().filter(d -> feature.equals(d.feature())).findFirst();
    }
}
