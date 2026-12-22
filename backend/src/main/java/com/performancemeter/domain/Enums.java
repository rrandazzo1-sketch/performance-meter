package com.performancemeter.domain;

/** Enumerazioni del dominio Digital BSC. */
public final class Enums {

    private Enums() {
    }

    /** Le quattro prospettive classiche (Kaplan & Norton) mantenute dalla tesi. */
    public enum Perspective {
        FINANCIAL("Finanziaria", 1.0),
        CUSTOMER("Cliente", 1.1),
        INTERNAL_PROCESS("Processi interni", 1.2),
        LEARNING_GROWTH("Apprendimento e crescita", 1.3);

        private final String label;
        /** Leva causale: più a monte nella strategy map = più leva sugli esiti (scelta app per la prioritizzazione). */
        private final double causalLeverage;

        Perspective(String label, double causalLeverage) {
            this.label = label;
            this.causalLeverage = causalLeverage;
        }

        public String label() {
            return label;
        }

        public double causalLeverage() {
            return causalLeverage;
        }
    }

    public enum Direction { HIGHER, LOWER }

    public enum KpiKind { LEADING, LAGGING }

    /** Provenienza/affidabilità del dato (orientamento temporale ibrido della tesi). */
    public enum DataQuality {
        /** misurato da sistemi o bilanci */
        MEASURED,
        /** valore riportato da fonte esterna (es. Cerved) senza i componenti per ricalcolarlo */
        REPORTED,
        /** stima manageriale o campionaria */
        ESTIMATED,
        /** target-only: KPI prospettico senza baseline */
        PROSPECTIVE,
        /** valore imputato dal modello (mediana di riferimento) */
        IMPUTED
    }

    public enum Status { GREEN, YELLOW, RED, NO_DATA, NO_TARGET }
}
