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

import java.time.OffsetDateTime;

/** Audit di un import dati (CSV/JSON). */
@Entity
@Table(name = "data_import")
public class DataImport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    private String filename;
    @Column(nullable = false)
    private String format;
    @Column(name = "rows_total", nullable = false)
    private int rowsTotal;
    @Column(name = "rows_ok", nullable = false)
    private int rowsOk;
    @Column(name = "rows_error", nullable = false)
    private int rowsError;
    @Column(nullable = false)
    private String status;
    private String errors;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected DataImport() {
    }

    public DataImport(Company company, String filename, String format, int rowsTotal, int rowsOk, int rowsError,
                      String status, String errors) {
        this.company = company;
        this.filename = filename;
        this.format = format;
        this.rowsTotal = rowsTotal;
        this.rowsOk = rowsOk;
        this.rowsError = rowsError;
        this.status = status;
        this.errors = errors;
    }

    public Long getId() { return id; }
    public String getFilename() { return filename; }
    public String getFormat() { return format; }
    public int getRowsTotal() { return rowsTotal; }
    public int getRowsOk() { return rowsOk; }
    public int getRowsError() { return rowsError; }
    public String getStatus() { return status; }
    public String getErrors() { return errors; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
