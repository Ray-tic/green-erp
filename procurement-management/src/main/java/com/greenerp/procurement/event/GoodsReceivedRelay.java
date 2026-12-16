package com.greenerp.procurement.event;

import com.greenerp.procurement.order.PurchaseOrder;
import com.greenerp.procurement.order.Reception;
import com.greenerp.procurement.order.ReceptionRepository;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// Les réceptions sont la file d'attente de l'outbox : un événement n'est marqué publié qu'après l'envoi,
// donc une indisponibilité du broker retarde la mise à jour du stock mais ne la perd jamais.
// La livraison est « au moins une fois » : le Core ignore les doublons grâce à la référence externe.
@Component
public class GoodsReceivedRelay {

    private static final Logger log = LoggerFactory.getLogger(GoodsReceivedRelay.class);

    private final ReceptionRepository receptionRepository;
    private final RabbitTemplate rabbitTemplate;

    public GoodsReceivedRelay(ReceptionRepository receptionRepository, RabbitTemplate rabbitTemplate) {
        this.receptionRepository = receptionRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${procurement.outbox.relay-delay-ms:5000}")
    @Transactional
    public void publishPending() {
        for (Reception reception : receptionRepository.findTop50ByEventPublishedAtIsNullOrderByIdAsc()) {
            try {
                rabbitTemplate.convertAndSend(
                        RabbitMqConfig.PROCUREMENT_EXCHANGE, RabbitMqConfig.GOODS_RECEIVED_ROUTING_KEY, toEvent(reception));
                reception.setEventPublishedAt(Instant.now());
                log.info("GoodsReceived publié pour la réception {} (eventId={})", reception.getId(), reception.getEventId());
            } catch (AmqpException exception) {
                log.error("Échec de publication de GoodsReceived pour la réception {}, nouvelle tentative au prochain cycle",
                        reception.getId(), exception);
                return;
            }
        }
    }

    private GoodsReceived toEvent(Reception reception) {
        PurchaseOrder order = reception.getPurchaseOrder();
        return new GoodsReceived(
                reception.getEventId(),
                GoodsReceived.CURRENT_VERSION,
                reception.getReceivedAt(),
                reception.getId(),
                order.getId(),
                order.getProductId(),
                order.getProductReference(),
                order.getDestinationWarehouseId(),
                reception.getQuantity(),
                order.getUnit(),
                order.getSupplier().getName(),
                order.getOriginCountry(),
                order.getTransportMode().name(),
                order.getCo2ePerUnitKg(),
                order.getDataQuality() == null ? null : order.getDataQuality().name());
    }
}
