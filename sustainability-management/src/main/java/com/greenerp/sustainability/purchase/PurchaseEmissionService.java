package com.greenerp.sustainability.purchase;

import com.greenerp.sustainability.common.DataQuality;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseEmissionService {

    public static final String METHOD = "QUANTITY_X_SUPPLIER_CO2E_PER_UNIT_V1";
    private static final int MIN_EVENT_VERSION = 1;
    private static final int MAX_EVENT_VERSION = 2;
    private static final int RESULT_SCALE = 3;
    private static final String UNKNOWN_SUPPLIER = "inconnu";

    private static final Logger log = LoggerFactory.getLogger(PurchaseEmissionService.class);

    private final PurchaseEmissionRepository repository;

    public PurchaseEmissionService(PurchaseEmissionRepository repository) {
        this.repository = repository;
    }

    // Idempotent sur l'identifiant de réception. Sans donnée CO2e du fournisseur, aucune émission n'est
    // estimée : la réception est enregistrée avec le statut NO_ENVIRONMENTAL_DATA et un résultat nul.
    @Transactional
    public void record(GoodsReceivedMessage message) {
        if (message.version() < MIN_EVENT_VERSION || message.version() > MAX_EVENT_VERSION) {
            throw new IllegalStateException("Version de GoodsReceived non supportée : " + message.version());
        }
        if (repository.existsByReceptionId(message.receptionId())) {
            log.info("Réception {} déjà enregistrée, ignorée", message.receptionId());
            return;
        }
        String supplier = Objects.requireNonNullElse(message.supplierName(), UNKNOWN_SUPPLIER);

        PurchaseEmission emission = new PurchaseEmission();
        emission.setReceptionId(message.receptionId());
        emission.setPurchaseOrderId(message.purchaseOrderId());
        emission.setEventId(message.eventId());
        emission.setProductReference(message.productReference());
        emission.setSupplierName(supplier);
        emission.setQuantity(message.quantity());
        emission.setUnit(message.unit());
        emission.setOriginCountry(message.originCountry());
        emission.setTransportMode(message.transportMode());
        emission.setMethod(METHOD);
        emission.setReceivedOn(LocalDate.ofInstant(message.occurredAt(), ZoneOffset.UTC));

        if (message.co2ePerUnitKg() != null && message.dataQuality() != null) {
            DataQuality quality = DataQuality.valueOf(message.dataQuality());
            emission.setCo2ePerUnitKg(message.co2ePerUnitKg());
            emission.setDataQuality(quality);
            emission.setResultKgCo2e(
                    message.quantity().multiply(message.co2ePerUnitKg()).setScale(RESULT_SCALE, RoundingMode.HALF_UP));
            emission.setStatus(PurchaseEmissionStatus.CALCULATED);
            emission.setEstimate(quality != DataQuality.VERIFIED);
            emission.setSource("CO2e déclaré par le fournisseur " + supplier + " dans son offre (commande "
                    + message.purchaseOrderId() + ")");
        } else {
            emission.setStatus(PurchaseEmissionStatus.NO_ENVIRONMENTAL_DATA);
            emission.setSource("Aucune donnée environnementale dans l'offre du fournisseur " + supplier
                    + " (commande " + message.purchaseOrderId() + ")");
        }
        repository.save(emission);
        log.info("Émissions d'achat enregistrées pour la réception {} : {}", message.receptionId(), emission.getStatus());
    }
}
