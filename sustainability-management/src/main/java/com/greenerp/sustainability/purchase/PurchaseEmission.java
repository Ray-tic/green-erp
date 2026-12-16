package com.greenerp.sustainability.purchase;

import com.greenerp.sustainability.common.DataQuality;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "purchase_emission")
public class PurchaseEmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reception_id", nullable = false, unique = true)
    private Long receptionId;

    @Column(name = "purchase_order_id", nullable = false)
    private Long purchaseOrderId;

    @Column(name = "event_id", nullable = false, unique = true)
    private UUID eventId;

    @Column(name = "product_reference", nullable = false, length = 50)
    private String productReference;

    @Column(name = "supplier_name", nullable = false, length = 150)
    private String supplierName;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Column(nullable = false, length = 20)
    private String unit;

    @Column(name = "co2e_per_unit_kg", precision = 14, scale = 4)
    private BigDecimal co2ePerUnitKg;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_quality", length = 10)
    private DataQuality dataQuality;

    @Column(name = "origin_country", length = 80)
    private String originCountry;

    @Column(name = "transport_mode", length = 10)
    private String transportMode;

    @Column(name = "result_kg_co2e", precision = 14, scale = 3)
    private BigDecimal resultKgCo2e;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private PurchaseEmissionStatus status;

    @Column
    private Boolean estimate;

    @Column(nullable = false, length = 60)
    private String method;

    @Column(nullable = false, length = 255)
    private String source;

    @Column(name = "received_on", nullable = false)
    private LocalDate receivedOn;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getReceptionId() {
        return receptionId;
    }

    public void setReceptionId(Long receptionId) {
        this.receptionId = receptionId;
    }

    public Long getPurchaseOrderId() {
        return purchaseOrderId;
    }

    public void setPurchaseOrderId(Long purchaseOrderId) {
        this.purchaseOrderId = purchaseOrderId;
    }

    public UUID getEventId() {
        return eventId;
    }

    public void setEventId(UUID eventId) {
        this.eventId = eventId;
    }

    public String getProductReference() {
        return productReference;
    }

    public void setProductReference(String productReference) {
        this.productReference = productReference;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public BigDecimal getCo2ePerUnitKg() {
        return co2ePerUnitKg;
    }

    public void setCo2ePerUnitKg(BigDecimal co2ePerUnitKg) {
        this.co2ePerUnitKg = co2ePerUnitKg;
    }

    public DataQuality getDataQuality() {
        return dataQuality;
    }

    public void setDataQuality(DataQuality dataQuality) {
        this.dataQuality = dataQuality;
    }

    public String getOriginCountry() {
        return originCountry;
    }

    public void setOriginCountry(String originCountry) {
        this.originCountry = originCountry;
    }

    public String getTransportMode() {
        return transportMode;
    }

    public void setTransportMode(String transportMode) {
        this.transportMode = transportMode;
    }

    public BigDecimal getResultKgCo2e() {
        return resultKgCo2e;
    }

    public void setResultKgCo2e(BigDecimal resultKgCo2e) {
        this.resultKgCo2e = resultKgCo2e;
    }

    public PurchaseEmissionStatus getStatus() {
        return status;
    }

    public void setStatus(PurchaseEmissionStatus status) {
        this.status = status;
    }

    public Boolean getEstimate() {
        return estimate;
    }

    public void setEstimate(Boolean estimate) {
        this.estimate = estimate;
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public LocalDate getReceivedOn() {
        return receivedOn;
    }

    public void setReceivedOn(LocalDate receivedOn) {
        this.receivedOn = receivedOn;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
