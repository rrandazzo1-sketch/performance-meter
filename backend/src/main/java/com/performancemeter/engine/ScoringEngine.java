package com.performancemeter.engine;

import com.performancemeter.domain.Enums.Direction;
import com.performancemeter.domain.Enums.Status;
import org.springframework.stereotype.Component;

/**
 * Confronto con il target e semafori.
 * Soglie (tesi §4.7): verde ≥ 90% del target, giallo 75-90%, rosso &lt; 75%, con override per KPI;
 * giallo anche se il KPI è vicino al target ma con trend in peggioramento (§2.4.7).
 * La formula di achievement e il cap sono scelte dell'app.
 */
@Component
public class ScoringEngine {

    /** Achievement massimo considerato nelle aggregazioni (0-100%). */
    public static final double AGGREGATION_CAP = 1.0;
    /** Achievement massimo esposto (evita valori fuori scala con baseline vicine a zero). */
    public static final double DISPLAY_CAP = 1.5;

    public enum Trend { IMPROVING, WORSENING, STABLE }

    public record Evaluation(Double achievement, Status status, String reason, Trend trend) {
    }

    public Double achievement(Direction direction, Double actual, Double target, Double targetMax) {
        if (actual == null || target == null) {
            return null;
        }
        double a;
        if (direction == Direction.HIGHER) {
            if (target > 0) {
                a = actual / target;
            } else {
                a = actual >= target ? 1.0 : 0.0;
            }
            if (targetMax != null && actual >= target) {
                a = Math.max(a, 1.0);
            }
        } else {
            if (actual <= 0) {
                a = target >= actual ? DISPLAY_CAP : 0.0;
            } else if (target <= 0) {
                a = 0.0;
            } else {
                a = target / actual;
            }
        }
        return Math.max(0.0, Math.min(DISPLAY_CAP, a));
    }

    public Trend trend(Direction direction, Double actual, Double previous) {
        if (actual == null || previous == null) {
            return null;
        }
        double tol = Math.max(1e-9, Math.abs(previous) * 0.005);
        double delta = actual - previous;
        if (Math.abs(delta) <= tol) {
            return Trend.STABLE;
        }
        boolean better = direction == Direction.HIGHER ? delta > 0 : delta < 0;
        return better ? Trend.IMPROVING : Trend.WORSENING;
    }

    public Evaluation evaluate(Direction direction, Double actual, Double previous, Double target, Double targetMax,
                               double greenFrom, double yellowFrom) {
        Trend trend = trend(direction, actual, previous);
        if (actual == null) {
            return new Evaluation(null, Status.NO_DATA, "dato non disponibile", null);
        }
        if (target == null) {
            return new Evaluation(null, Status.NO_TARGET, "target non definito", trend);
        }
        double a = achievement(direction, actual, target, targetMax);
        Status s;
        String reason;
        if (a >= greenFrom) {
            s = Status.GREEN;
            reason = a >= 1.0 ? "target raggiunto" : "in linea con il target";
            if (a < 1.0 && trend == Trend.WORSENING) {
                s = Status.YELLOW;
                reason = "vicino al target ma in peggioramento";
            }
        } else if (a >= yellowFrom) {
            s = Status.YELLOW;
            reason = "leggermente sotto il target";
        } else {
            s = Status.RED;
            reason = "significativamente sotto il target";
        }
        return new Evaluation(a, s, reason, trend);
    }
}
