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

/** Configurazione di un KPI per un'azienda: attivazione, target, soglie semaforiche specifiche, peso, owner. */
@Entity
@Table(name = "kpi_config")
public class KpiConfig {

    public static final double DEFAULT_GREEN_FROM = 0.90;
    public static final double DEFAULT_YELLOW_FROM = 0.75;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(name = "kpi_code", nullable = false)
    private String kpiCode;

    @Column(nullable = false)
    private boolean active = true;

    private Double target;
    @Column(name = "target_max")
    private Double targetMax;

    /** Achievement minimo per il verde (default tesi: 90% del target). */
    @Column(name = "green_from", nullable = false)
    private double greenFrom = DEFAULT_GREEN_FROM;
    /** Achievement minimo per il giallo (default tesi: 75% del target). */
    @Column(name = "yellow_from", nullable = false)
    private double yellowFrom = DEFAULT_YELLOW_FROM;

    @Column(nullable = false)
    private double weight = 1.0;

    private String owner;
    private String note;

    protected KpiConfig() {
    }

    public KpiConfig(Company company, String kpiCode) {
        this.company = company;
        this.kpiCode = kpiCode;
    }

    public Long getId() { return id; }
    public Company getCompany() { return company; }
    public String getKpiCode() { return kpiCode; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Double getTarget() { return target; }
    public void setTarget(Double target) { this.target = target; }
    public Double getTargetMax() { return targetMax; }
    public void setTargetMax(Double targetMax) { this.targetMax = targetMax; }
    public double getGreenFrom() { return greenFrom; }
    public void setGreenFrom(double greenFrom) { this.greenFrom = greenFrom; }
    public double getYellowFrom() { return yellowFrom; }
    public void setYellowFrom(double yellowFrom) { this.yellowFrom = yellowFrom; }
    public double getWeight() { return weight; }
    public void setWeight(double weight) { this.weight = weight; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
