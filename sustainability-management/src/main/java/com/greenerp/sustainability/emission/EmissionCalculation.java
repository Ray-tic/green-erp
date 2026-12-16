package com.greenerp.sustainability.emission;

import com.greenerp.sustainability.common.DataQuality;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "emission_calculation")
public class EmissionCalculation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_type", nullable = false, length = 12)
    @Enumerated(EnumType.STRING)
    private EmissionSourceType sourceType;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Column(name = "input_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal inputQuantity;

    @Column(name = "input_unit", nullable = false, length = 20)
    private String inputUnit;

    @Column(name = "input_data_quality", nullable = false, length = 10)
    @Enumerated(EnumType.STRING)
    private DataQuality inputDataQuality;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "factor_id", nullable = false)
    private EmissionFactor factor;

    @Column(name = "factor_value", nullable = false, precision = 14, scale = 6)
    private BigDecimal factorValue;

    @Column(name = "factor_unit", nullable = false, length = 20)
    private String factorUnit;

    @Column(name = "factor_source", nullable = false, length = 255)
    private String factorSource;

    @Column(name = "factor_valid_from", nullable = false)
    private LocalDate factorValidFrom;

    @Column(name = "result_kg_co2e", nullable = false, precision = 14, scale = 3)
    private BigDecimal resultKgCo2e;

    @Column(nullable = false)
    private boolean estimate;

    @Column(nullable = false, length = 60)
    private String method;

    @Column(name = "calculated_at", nullable = false, updatable = false)
    private Instant calculatedAt;

    @Column(name = "superseded_at")
    private Instant supersededAt;

    @PrePersist
    void onCreate() {
        calculatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public EmissionSourceType getSourceType() {
        return sourceType;
    }

    public void setSourceType(EmissionSourceType sourceType) {
        this.sourceType = sourceType;
    }

    public Long getSourceId() {
        return sourceId;
    }

    public void setSourceId(Long sourceId) {
        this.sourceId = sourceId;
    }

    public BigDecimal getInputQuantity() {
        return inputQuantity;
    }

    public void setInputQuantity(BigDecimal inputQuantity) {
        this.inputQuantity = inputQuantity;
    }

    public String getInputUnit() {
        return inputUnit;
    }

    public void setInputUnit(String inputUnit) {
        this.inputUnit = inputUnit;
    }

    public DataQuality getInputDataQuality() {
        return inputDataQuality;
    }

    public void setInputDataQuality(DataQuality inputDataQuality) {
        this.inputDataQuality = inputDataQuality;
    }

    public EmissionFactor getFactor() {
        return factor;
    }

    public void setFactor(EmissionFactor factor) {
        this.factor = factor;
    }

    public BigDecimal getFactorValue() {
        return factorValue;
    }

    public void setFactorValue(BigDecimal factorValue) {
        this.factorValue = factorValue;
    }

    public String getFactorUnit() {
        return factorUnit;
    }

    public void setFactorUnit(String factorUnit) {
        this.factorUnit = factorUnit;
    }

    public String getFactorSource() {
        return factorSource;
    }

    public void setFactorSource(String factorSource) {
        this.factorSource = factorSource;
    }

    public LocalDate getFactorValidFrom() {
        return factorValidFrom;
    }

    public void setFactorValidFrom(LocalDate factorValidFrom) {
        this.factorValidFrom = factorValidFrom;
    }

    public BigDecimal getResultKgCo2e() {
        return resultKgCo2e;
    }

    public void setResultKgCo2e(BigDecimal resultKgCo2e) {
        this.resultKgCo2e = resultKgCo2e;
    }

    public boolean isEstimate() {
        return estimate;
    }

    public void setEstimate(boolean estimate) {
        this.estimate = estimate;
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public Instant getCalculatedAt() {
        return calculatedAt;
    }

    public void setCalculatedAt(Instant calculatedAt) {
        this.calculatedAt = calculatedAt;
    }

    public Instant getSupersededAt() {
        return supersededAt;
    }

    public void setSupersededAt(Instant supersededAt) {
        this.supersededAt = supersededAt;
    }
}
