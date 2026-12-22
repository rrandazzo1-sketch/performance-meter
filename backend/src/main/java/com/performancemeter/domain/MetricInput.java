package com.performancemeter.domain;

import com.performancemeter.domain.Enums.DataQuality;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Valore operativo/digitale di un periodo: può essere il valore diretto di un KPI (code = codice KPI)
 * oppure un componente da cui il KPI viene calcolato (es. crm_active_users).
 */
@Entity
@Table(name = "metric_input")
public class MetricInput {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(nullable = false)
    private String period;

    @Column(nullable = false)
    private String code;

    @Column(name = "metric_value", nullable = false)
    private double value;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DataQuality quality = DataQuality.MEASURED;

    private String source;
    private String note;

    protected MetricInput() {
    }

    public MetricInput(Company company, String period, String code, double value, DataQuality quality) {
        this.company = company;
        this.period = period;
        this.code = code;
        this.value = value;
        this.quality = quality;
    }

    public Long getId() { return id; }
    public Company getCompany() { return company; }
    public String getPeriod() { return period; }
    public String getCode() { return code; }
    public double getValue() { return value; }
    public void setValue(double value) { this.value = value; }
    public DataQuality getQuality() { return quality; }
    public void setQuality(DataQuality quality) { this.quality = quality; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
