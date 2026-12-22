package com.performancemeter.catalog;

import com.performancemeter.domain.Enums.Direction;
import com.performancemeter.domain.Enums.KpiKind;
import com.performancemeter.domain.Enums.Perspective;

/**
 * Definizione di un KPI (dal catalogo). {@code components} descrive un eventuale calcolo
 * a partire da input grezzi: value = num / den × scale.
 */
public record KpiDefinition(
        String code,
        String name,
        Perspective perspective,
        String unit,
        Direction direction,
        KpiKind kind,
        String frequency,
        String source,
        String formula,
        String thesisRef,
        Components components,
        String feature,
        Double featureScale,
        boolean auxiliary) {

    public record Components(String num, String den, Double scale) {
    }

    public boolean isFinancial() {
        return "financial".equals(source);
    }

    public boolean isComposite() {
        return "composite".equals(source);
    }
}
