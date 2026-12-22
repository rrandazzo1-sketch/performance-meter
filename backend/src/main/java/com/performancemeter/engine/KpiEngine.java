package com.performancemeter.engine;

import com.performancemeter.catalog.KpiCatalog;
import com.performancemeter.catalog.KpiDefinition;
import com.performancemeter.domain.Enums.DataQuality;
import com.performancemeter.domain.FinancialStatement;
import com.performancemeter.domain.MetricInput;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Motore deterministico: calcola il valore di ogni KPI di un periodo con le formule della tesi (§3.3.1, §2.2-2.4).
 * Precedenza: (1) valore diretto importato con lo stesso codice del KPI; (2) componenti grezzi (num/den);
 * (3) formula di bilancio. Ogni valore porta con sé la qualità del dato.
 */
@Component
public class KpiEngine {

    private static final java.util.Set<String> PERIOD_SENSITIVE = java.util.Set.of("ROI", "ROE", "ROA", "ASSET_TURN", "DIG_INV_INT");

    public record ComputedValue(Double value, DataQuality quality, String note) {
        static ComputedValue missing(String note) {
            return new ComputedValue(null, null, note);
        }

        public boolean present() {
            return value != null && !value.isNaN() && !value.isInfinite();
        }
    }

    private final KpiCatalog catalog;

    public KpiEngine(KpiCatalog catalog) {
        this.catalog = catalog;
    }

    public Map<String, ComputedValue> computeAll(PeriodData data) {
        Map<String, ComputedValue> out = new LinkedHashMap<>();
        for (KpiDefinition d : catalog.all()) {
            if (!d.isComposite()) {
                out.put(d.code(), compute(d, data));
            }
        }
        for (KpiDefinition d : catalog.all()) {
            if (d.isComposite()) {
                out.put(d.code(), composite(d, data, out));
            }
        }
        return out;
    }

    public ComputedValue compute(KpiDefinition d, PeriodData data) {
        MetricInput direct = data.metrics().get(d.code());
        if (direct != null) {
            DataQuality q = d.isFinancial() && direct.getQuality() == DataQuality.MEASURED ? DataQuality.REPORTED : direct.getQuality();
            return new ComputedValue(direct.getValue(), q, direct.getNote());
        }
        if ("OEE".equals(d.code())) {
            return oee(data);
        }
        if ("DIG_ROI".equals(d.code())) {
            return digitalRoi(data);
        }
        if (d.components() != null && d.components().den() != null) {
            return ratio(data, d.components());
        }
        if (d.isFinancial()) {
            return financial(d.code(), data);
        }
        return ComputedValue.missing(null);
    }

    private ComputedValue ratio(PeriodData data, KpiDefinition.Components c) {
        MetricInput num = data.metrics().get(c.num());
        MetricInput den = data.metrics().get(c.den());
        if (num == null || den == null || den.getValue() == 0) {
            return ComputedValue.missing(null);
        }
        double scale = c.scale() == null ? 1.0 : c.scale();
        DataQuality q = worst(num.getQuality(), den.getQuality());
        return new ComputedValue(num.getValue() / den.getValue() * scale, q, "calcolato da " + c.num() + " / " + c.den());
    }

    private ComputedValue oee(PeriodData data) {
        MetricInput a = data.metrics().get("oee_availability");
        MetricInput p = data.metrics().get("oee_performance");
        MetricInput q = data.metrics().get("oee_quality");
        if (a == null || p == null || q == null) {
            return ComputedValue.missing(null);
        }
        double v = frac(a.getValue()) * frac(p.getValue()) * frac(q.getValue()) * 100.0;
        return new ComputedValue(v, worst(a.getQuality(), worst(p.getQuality(), q.getQuality())),
                "disponibilità × performance × qualità");
    }

    /** Accetta componenti OEE espressi come frazione (0.85) o percentuale (85). */
    private static double frac(double v) {
        return v > 1.0 ? v / 100.0 : v;
    }

    private ComputedValue digitalRoi(PeriodData data) {
        MetricInput benefit = data.metrics().get("DIG_BENEFIT");
        double inv = data.cumulativeDigitalInvestment();
        if (benefit == null) {
            return ComputedValue.missing(inv > 0
                    ? "investimento digitale cumulato " + Math.round(inv) + " €: manca il beneficio attribuito (DIG_BENEFIT)"
                    : null);
        }
        if (inv <= 0) {
            return ComputedValue.missing("investimento digitale cumulato nullo");
        }
        return new ComputedValue((benefit.getValue() - inv) / inv * 100.0, benefit.getQuality(),
                "beneficio attribuito vs investimento cumulato");
    }

    private ComputedValue financial(String code, PeriodData data) {
        FinancialStatement f = data.fin();
        if (f == null) {
            return ComputedValue.missing(null);
        }
        double days = data.period().days();
        Double v = switch (code) {
            case "ROI" -> div(f.getEbit(), sum(f.getEquity(), f.getNetDebt()), 100);
            case "ROS" -> div(f.getEbit(), f.salesOrRevenue(), 100);
            case "EBITDA" -> ebitda(f);
            case "EBITDA_M" -> div(ebitda(f), f.salesOrRevenue(), 100);
            case "REV_G" -> data.prevFin() == null ? null : growth(f.getRevenue(), data.prevFin().getRevenue());
            case "DIO" -> div(f.getInventory(), f.getCogs(), days);
            case "DSO" -> div(f.getTradeReceivables(), f.salesOrRevenue(), days);
            case "DPO" -> div(f.getTradePayables(), f.getCogs(), days);
            case "CCC" -> {
                Double dio = div(f.getInventory(), f.getCogs(), days);
                Double dso = div(f.getTradeReceivables(), f.salesOrRevenue(), days);
                Double dpo = div(f.getTradePayables(), f.getCogs(), days);
                yield dio == null || dso == null || dpo == null ? null : dio + dso - dpo;
            }
            case "DIG_REV" -> div(f.getDigitalRevenue(), f.getRevenue(), 100);
            case "DIG_INV_INT" -> div(f.getDigitalInvestment(), f.getRevenue(), 100);
            case "ROE" -> div(f.getNetIncome(), f.getEquity(), 100);
            case "ROA" -> div(f.getEbit(), f.getTotalAssets(), 100);
            case "ASSET_TURN" -> div(f.getRevenue(), f.getTotalAssets(), 1);
            default -> null;
        };
        if (v == null) {
            return ComputedValue.missing(null);
        }
        // solo i rapporti flusso/stock dipendono dalla durata del periodo (i margini no; DIO/DSO/DPO usano già i giorni del periodo)
        String note = data.period().isAnnual() || !PERIOD_SENSITIVE.contains(code) ? null
                : "periodo di " + data.period().months() + " mesi, valore non annualizzato";
        return new ComputedValue(v, DataQuality.MEASURED, note);
    }

    private ComputedValue composite(KpiDefinition d, PeriodData data, Map<String, ComputedValue> computed) {
        MetricInput direct = data.metrics().get(d.code());
        if (direct != null) {
            return new ComputedValue(direct.getValue(), direct.getQuality(), direct.getNote());
        }
        // Digital Adoption Index (§4.7): media di BI, CRM, competenza e-commerce normalizzata — pesi uguali (scelta app)
        ComputedValue bi = computed.get("BI_ADOPT");
        ComputedValue crm = computed.get("CRM_ADOPT");
        ComputedValue ecom = computed.get("ECOM_PROF");
        double[] parts = Stream.of(
                        bi != null && bi.present() ? bi.value() / 100.0 : null,
                        crm != null && crm.present() ? crm.value() / 100.0 : null,
                        ecom != null && ecom.present() ? ecom.value() / 5.0 : null)
                .filter(x -> x != null).mapToDouble(Double::doubleValue).toArray();
        if (parts.length < 2) {
            return ComputedValue.missing(null);
        }
        double mean = java.util.Arrays.stream(parts).average().orElse(0);
        return new ComputedValue(mean * 100.0, DataQuality.MEASURED, "media di " + parts.length + " componenti");
    }

    static Double ebitda(FinancialStatement f) {
        if (f.getEbit() != null && f.getDepreciation() != null) {
            return f.getEbit() + f.getDepreciation();
        }
        if (f.getRevenue() != null && f.getOperatingCosts() != null) {
            return f.getRevenue() - f.getOperatingCosts();
        }
        return null;
    }

    static Double div(Double a, Double b, double scale) {
        if (a == null || b == null || b == 0.0) {
            return null;
        }
        return a / b * scale;
    }

    static Double sum(Double a, Double b) {
        return a == null || b == null ? null : a + b;
    }

    static Double growth(Double now, Double before) {
        return now == null || before == null || before == 0.0 ? null : (now / before - 1.0) * 100.0;
    }

    static DataQuality worst(DataQuality a, DataQuality b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.ordinal() >= b.ordinal() ? a : b;
    }
}
