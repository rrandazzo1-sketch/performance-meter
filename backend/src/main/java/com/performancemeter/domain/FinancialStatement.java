package com.performancemeter.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Dati di bilancio di un periodo (importi in euro). Tutti i campi sono opzionali:
 * il motore calcola solo i KPI per cui sono disponibili gli input.
 */
@Entity
@Table(name = "financial_statement")
public class FinancialStatement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(nullable = false)
    private String period;

    /** Valore della produzione (ricavi in senso ampio, §3.3). */
    private Double revenue;
    /** Ricavi delle vendite (denominatore di ROS, EBITDA margin, DSO nella tesi). */
    private Double salesRevenue;
    /** Costi operativi esclusi ammortamenti. */
    private Double operatingCosts;
    private Double ebit;
    private Double depreciation;
    private Double netIncome;
    private Double totalAssets;
    private Double equity;
    private Double netDebt;
    private Double inventory;
    private Double tradeReceivables;
    private Double tradePayables;
    /** Costo del venduto ≈ materie prime + servizi + godimento beni di terzi (§3.3). */
    private Double cogs;
    private Double digitalRevenue;
    private Double digitalInvestment;
    private String source;

    protected FinancialStatement() {
    }

    public FinancialStatement(Company company, String period) {
        this.company = company;
        this.period = period;
    }

    /** Campi importabili via CSV/JSON con prefisso "fin." (es. fin.revenue). */
    public static final Map<String, BiConsumer<FinancialStatement, Double>> SETTERS = Map.ofEntries(
            Map.entry("revenue", FinancialStatement::setRevenue),
            Map.entry("sales_revenue", FinancialStatement::setSalesRevenue),
            Map.entry("operating_costs", FinancialStatement::setOperatingCosts),
            Map.entry("ebit", FinancialStatement::setEbit),
            Map.entry("depreciation", FinancialStatement::setDepreciation),
            Map.entry("net_income", FinancialStatement::setNetIncome),
            Map.entry("total_assets", FinancialStatement::setTotalAssets),
            Map.entry("equity", FinancialStatement::setEquity),
            Map.entry("net_debt", FinancialStatement::setNetDebt),
            Map.entry("inventory", FinancialStatement::setInventory),
            Map.entry("trade_receivables", FinancialStatement::setTradeReceivables),
            Map.entry("trade_payables", FinancialStatement::setTradePayables),
            Map.entry("cogs", FinancialStatement::setCogs),
            Map.entry("digital_revenue", FinancialStatement::setDigitalRevenue),
            Map.entry("digital_investment", FinancialStatement::setDigitalInvestment));

    public static final Map<String, Function<FinancialStatement, Double>> GETTERS = Map.ofEntries(
            Map.entry("revenue", FinancialStatement::getRevenue),
            Map.entry("sales_revenue", FinancialStatement::getSalesRevenue),
            Map.entry("operating_costs", FinancialStatement::getOperatingCosts),
            Map.entry("ebit", FinancialStatement::getEbit),
            Map.entry("depreciation", FinancialStatement::getDepreciation),
            Map.entry("net_income", FinancialStatement::getNetIncome),
            Map.entry("total_assets", FinancialStatement::getTotalAssets),
            Map.entry("equity", FinancialStatement::getEquity),
            Map.entry("net_debt", FinancialStatement::getNetDebt),
            Map.entry("inventory", FinancialStatement::getInventory),
            Map.entry("trade_receivables", FinancialStatement::getTradeReceivables),
            Map.entry("trade_payables", FinancialStatement::getTradePayables),
            Map.entry("cogs", FinancialStatement::getCogs),
            Map.entry("digital_revenue", FinancialStatement::getDigitalRevenue),
            Map.entry("digital_investment", FinancialStatement::getDigitalInvestment));

    /** Ricavi di riferimento per i rapporti: ricavi delle vendite se disponibili, altrimenti valore della produzione. */
    public Double salesOrRevenue() {
        return salesRevenue != null ? salesRevenue : revenue;
    }

    public Long getId() { return id; }
    public Company getCompany() { return company; }
    public String getPeriod() { return period; }
    public Double getRevenue() { return revenue; }
    public void setRevenue(Double v) { revenue = v; }
    public Double getSalesRevenue() { return salesRevenue; }
    public void setSalesRevenue(Double v) { salesRevenue = v; }
    public Double getOperatingCosts() { return operatingCosts; }
    public void setOperatingCosts(Double v) { operatingCosts = v; }
    public Double getEbit() { return ebit; }
    public void setEbit(Double v) { ebit = v; }
    public Double getDepreciation() { return depreciation; }
    public void setDepreciation(Double v) { depreciation = v; }
    public Double getNetIncome() { return netIncome; }
    public void setNetIncome(Double v) { netIncome = v; }
    public Double getTotalAssets() { return totalAssets; }
    public void setTotalAssets(Double v) { totalAssets = v; }
    public Double getEquity() { return equity; }
    public void setEquity(Double v) { equity = v; }
    public Double getNetDebt() { return netDebt; }
    public void setNetDebt(Double v) { netDebt = v; }
    public Double getInventory() { return inventory; }
    public void setInventory(Double v) { inventory = v; }
    public Double getTradeReceivables() { return tradeReceivables; }
    public void setTradeReceivables(Double v) { tradeReceivables = v; }
    public Double getTradePayables() { return tradePayables; }
    public void setTradePayables(Double v) { tradePayables = v; }
    public Double getCogs() { return cogs; }
    public void setCogs(Double v) { cogs = v; }
    public Double getDigitalRevenue() { return digitalRevenue; }
    public void setDigitalRevenue(Double v) { digitalRevenue = v; }
    public Double getDigitalInvestment() { return digitalInvestment; }
    public void setDigitalInvestment(Double v) { digitalInvestment = v; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
