package com.performancemeter.domain;

import com.performancemeter.domain.Enums.Perspective;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.Map;

@Entity
@Table(name = "company")
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String sector;

    @Column(name = "template_code", nullable = false)
    private String templateCode;

    /** Crescita attesa del mercato (frazione), feature esogena del modello predittivo. */
    @Column(name = "market_growth", nullable = false)
    private double marketGrowth = 0.03;

    @Column(name = "w_financial", nullable = false)
    private double weightFinancial = 0.25;
    @Column(name = "w_customer", nullable = false)
    private double weightCustomer = 0.25;
    @Column(name = "w_process", nullable = false)
    private double weightProcess = 0.25;
    @Column(name = "w_learning", nullable = false)
    private double weightLearning = 0.25;

    @Column(nullable = false)
    private boolean demo;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected Company() {
    }

    public Company(String name, String sector, String templateCode) {
        this.name = name;
        this.sector = sector;
        this.templateCode = templateCode;
    }

    public Map<Perspective, Double> perspectiveWeights() {
        Map<Perspective, Double> w = new EnumMap<>(Perspective.class);
        w.put(Perspective.FINANCIAL, weightFinancial);
        w.put(Perspective.CUSTOMER, weightCustomer);
        w.put(Perspective.INTERNAL_PROCESS, weightProcess);
        w.put(Perspective.LEARNING_GROWTH, weightLearning);
        return w;
    }

    public void setPerspectiveWeights(Map<Perspective, Double> w) {
        weightFinancial = w.getOrDefault(Perspective.FINANCIAL, weightFinancial);
        weightCustomer = w.getOrDefault(Perspective.CUSTOMER, weightCustomer);
        weightProcess = w.getOrDefault(Perspective.INTERNAL_PROCESS, weightProcess);
        weightLearning = w.getOrDefault(Perspective.LEARNING_GROWTH, weightLearning);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSector() {
        return sector;
    }

    public void setSector(String sector) {
        this.sector = sector;
    }

    public String getTemplateCode() {
        return templateCode;
    }

    public double getMarketGrowth() {
        return marketGrowth;
    }

    public void setMarketGrowth(double marketGrowth) {
        this.marketGrowth = marketGrowth;
    }

    public boolean isDemo() {
        return demo;
    }

    public void setDemo(boolean demo) {
        this.demo = demo;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
