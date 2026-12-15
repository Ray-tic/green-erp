package com.greenerp.core.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class LowStockEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    // Publié après le commit : un rollback ne doit jamais émettre d'événement. Limite connue : si le broker
    // est indisponible à cet instant l'événement est perdu, un outbox transactionnel le corrigerait.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(LowStockDetected event) {
        try {
            rabbitTemplate.convertAndSend(RabbitMqConfig.STOCK_EXCHANGE, RabbitMqConfig.LOW_STOCK_ROUTING_KEY, event);
            log.info("LowStockDetected publié pour le produit {} (eventId={})", event.productReference(), event.eventId());
        } catch (AmqpException exception) {
            log.error("Échec de publication de LowStockDetected pour le produit {} (eventId={})",
                    event.productReference(), event.eventId(), exception);
        }
    }
}
