package com.performancemeter.catalog;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** Azioni manageriali per KPI (resources/catalog/playbook.json), tratte dalla tesi. */
@Component
public class Playbook {

    public record Action(String title, String description, int phase, String effort, String thesisRef) {
    }

    private record PlaybookFile(Map<String, String> phases, Map<String, List<Action>> actions) {
    }

    private final PlaybookFile file = Json.classpath("catalog/playbook.json", PlaybookFile.class);

    public List<Action> actionsFor(String kpiCode) {
        return file.actions().getOrDefault(kpiCode, List.of());
    }

    public String phaseLabel(int phase) {
        return file.phases().getOrDefault(String.valueOf(phase), "Fase " + phase);
    }
}
