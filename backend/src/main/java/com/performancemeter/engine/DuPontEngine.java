package com.performancemeter.engine;

import com.performancemeter.domain.FinancialStatement;
import org.springframework.stereotype.Component;

/**
 * Analisi DuPont (tesi §2.2.5): ROE = margine netto × rotazione dell'attivo × moltiplicatore del capitale.
 * Se è disponibile il periodo precedente, scompone la variazione del ROE nel contributo di ciascuna leva
 * (decomposizione logaritmica: ln ROE1/ROE0 = Σ ln(fattore1/fattore0)).
 */
@Component
public class DuPontEngine {

    public record Factors(Double netMargin, Double assetTurnover, Double equityMultiplier, Double roe,
                          Double operatingMargin, Double roa) {
    }

    public record Attribution(Double marginShare, Double turnoverShare, Double leverageShare) {
    }

    public record Result(String period, Factors factors, String previousPeriod, Factors previous,
                         Attribution roeChangeAttribution, String note) {
    }

    public Factors factors(FinancialStatement f) {
        if (f == null) {
            return new Factors(null, null, null, null, null, null);
        }
        Double margin = KpiEngine.div(f.getNetIncome(), f.getRevenue(), 1);
        Double turnover = KpiEngine.div(f.getRevenue(), f.getTotalAssets(), 1);
        Double multiplier = KpiEngine.div(f.getTotalAssets(), f.getEquity(), 1);
        Double roe = margin == null || turnover == null || multiplier == null ? null : margin * turnover * multiplier;
        Double opMargin = KpiEngine.div(f.getEbit(), f.salesOrRevenue(), 1);
        Double roa = KpiEngine.div(f.getEbit(), f.getTotalAssets(), 1);
        return new Factors(margin, turnover, multiplier, roe, opMargin, roa);
    }

    public Result analyze(String period, FinancialStatement current, String previousPeriod, FinancialStatement previous) {
        Factors now = factors(current);
        Factors before = previous == null ? null : factors(previous);
        Attribution attribution = null;
        String note = null;
        if (now.roe() == null) {
            note = "Per la DuPont servono utile netto, valore della produzione, totale attivo e patrimonio netto.";
        } else if (before != null && before.roe() != null) {
            if (positive(now) && positive(before)) {
                double lm = Math.log(now.netMargin() / before.netMargin());
                double lt = Math.log(now.assetTurnover() / before.assetTurnover());
                double ll = Math.log(now.equityMultiplier() / before.equityMultiplier());
                double total = lm + lt + ll;
                if (Math.abs(total) > 1e-12) {
                    attribution = new Attribution(lm / total, lt / total, ll / total);
                }
            } else {
                note = "Scomposizione della variazione non calcolabile con utile netto negativo.";
            }
        }
        return new Result(period, now, before == null ? null : previousPeriod, before, attribution, note);
    }

    private static boolean positive(Factors f) {
        return f.netMargin() > 0 && f.assetTurnover() > 0 && f.equityMultiplier() > 0;
    }
}
