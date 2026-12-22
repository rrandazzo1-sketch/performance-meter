package com.performancemeter.catalog;

import com.performancemeter.domain.Enums.Perspective;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Template di settore: insieme di KPI attivi con target e soglie di partenza. */
@Component
public class TemplateRegistry {

    public record TemplateKpi(String code, Double target, Double targetMax, Double greenFrom, Double yellowFrom,
                              String owner, String note) {
    }

    /** source: THESIS (derivato dalla tesi) oppure APP_DEFAULT (default dell'app). */
    public record Template(String code, String name, String sector, String description, String source,
                           Map<Perspective, Double> perspectiveWeights, List<TemplateKpi> kpis) {
    }

    private static final List<String> FILES = List.of("label-converter", "generic-manufacturing");

    private final Map<String, Template> templates = new LinkedHashMap<>();

    public TemplateRegistry(KpiCatalog catalog) {
        for (String f : FILES) {
            Template t = Json.classpath("catalog/templates/" + f + ".json", Template.class);
            t.kpis().forEach(k -> catalog.get(k.code())); // valida i codici all'avvio
            templates.put(t.code(), t);
        }
    }

    public Collection<Template> all() {
        return templates.values();
    }

    public Optional<Template> find(String code) {
        return Optional.ofNullable(templates.get(code));
    }
}
