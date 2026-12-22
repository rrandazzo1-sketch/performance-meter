package com.performancemeter.ml;

/** Funzione predittiva vettorizzata: una riga per scenario, una colonna per feature (ordine del model card). */
@FunctionalInterface
public interface Predictor {
    double[] predict(float[][] rows);
}
