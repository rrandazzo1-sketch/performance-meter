package com.performancemeter.engine;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Periodo di riferimento: "2024" (anno), "2025-H1" (semestre), "2025-Q3" (trimestre), "2025-07" (mese).
 * L'ordinamento è per data di fine periodo; a parità, il periodo più lungo viene prima.
 */
public record Period(String key, LocalDate end, int months) implements Comparable<Period> {

    private static final Pattern YEAR = Pattern.compile("^(\\d{4})$");
    private static final Pattern HALF = Pattern.compile("^(\\d{4})-H([12])$");
    private static final Pattern QUARTER = Pattern.compile("^(\\d{4})-Q([1-4])$");
    private static final Pattern MONTH = Pattern.compile("^(\\d{4})-(0[1-9]|1[0-2])$");

    public static Period parse(String key) {
        if (key == null) {
            throw new IllegalArgumentException("Periodo mancante");
        }
        String k = key.trim().toUpperCase();
        Matcher m;
        if ((m = YEAR.matcher(k)).matches()) {
            int y = Integer.parseInt(m.group(1));
            return new Period(k, LocalDate.of(y, 12, 31), 12);
        }
        if ((m = HALF.matcher(k)).matches()) {
            int y = Integer.parseInt(m.group(1));
            int h = Integer.parseInt(m.group(2));
            return new Period(k, YearMonth.of(y, h * 6).atEndOfMonth(), 6);
        }
        if ((m = QUARTER.matcher(k)).matches()) {
            int y = Integer.parseInt(m.group(1));
            int q = Integer.parseInt(m.group(2));
            return new Period(k, YearMonth.of(y, q * 3).atEndOfMonth(), 3);
        }
        if ((m = MONTH.matcher(k)).matches()) {
            return new Period(k, YearMonth.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))).atEndOfMonth(), 1);
        }
        throw new IllegalArgumentException("Formato periodo non valido: '" + key + "' (attesi: 2024, 2025-H1, 2025-Q3, 2025-07)");
    }

    public static boolean isValid(String key) {
        try {
            parse(key);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Stesso periodo dell'anno precedente (confronto YoY). */
    public Period previousComparable() {
        int y = end.getYear() - 1;
        String suffix = key.length() > 4 ? key.substring(4) : "";
        return parse(y + suffix);
    }

    /** Giorni del periodo usati negli indici di rotazione (365 per l'anno, 182.5 per il semestre…). */
    public double days() {
        return 365.0 * months / 12.0;
    }

    public boolean isAnnual() {
        return months == 12;
    }

    @Override
    public int compareTo(Period o) {
        int c = end.compareTo(o.end);
        return c != 0 ? c : Integer.compare(o.months, months);
    }
}
