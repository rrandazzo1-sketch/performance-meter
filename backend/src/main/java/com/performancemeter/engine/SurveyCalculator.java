package com.performancemeter.engine;

import java.util.List;

/**
 * Indicatori da survey clienti.
 * NPS standard: % promotori (9-10) − % detrattori (0-6) su scala 0-10.
 * Proxy della tesi (§3.3.3) quando esiste solo una scala Likert 1-5: media × 2 su scala 0-10 → ×20 in punti (es. 4.66 → 93).
 */
public final class SurveyCalculator {

    public record SurveyResult(Double nps, boolean npsIsProxy, Double csat, int responses,
                               Double promotersPct, Double detractorsPct) {
    }

    private SurveyCalculator() {
    }

    public static SurveyResult nps0to10(List<Double> scores) {
        validate(scores, 0, 10);
        long promoters = scores.stream().filter(s -> s >= 9).count();
        long detractors = scores.stream().filter(s -> s <= 6).count();
        double n = scores.size();
        double p = promoters / n * 100.0;
        double d = detractors / n * 100.0;
        return new SurveyResult(p - d, false, null, scores.size(), p, d);
    }

    public static SurveyResult likert1to5(List<Double> scores) {
        validate(scores, 1, 5);
        double mean = scores.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
        return new SurveyResult(mean * 20.0, true, mean, scores.size(), null, null);
    }

    private static void validate(List<Double> scores, double min, double max) {
        if (scores == null || scores.isEmpty()) {
            throw new IllegalArgumentException("Nessuna risposta");
        }
        for (Double s : scores) {
            if (s == null || s < min || s > max) {
                throw new IllegalArgumentException("Risposta fuori scala [" + min + "-" + max + "]: " + s);
            }
        }
    }
}
