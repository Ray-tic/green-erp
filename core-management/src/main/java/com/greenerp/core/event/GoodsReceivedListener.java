package com.greenerp.core.event;

import com.greenerp.core.stock.StockDtos;
import com.greenerp.core.stock.StockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class GoodsReceivedListener {

    private static final int MAX_SUPPORTED_EVENT_VERSION = 2;
    private static final String EVENT_AUTHOR = "event:GoodsReceived";

    private final StockService stockService;

    // La référence externe rend le traitement idempotent : une réception redélivrée ne modifie pas le stock deux fois.
    @RabbitListener(queues = RabbitMqConfig.GOODS_RECEIVED_QUEUE)
    public void onGoodsReceived(GoodsReceivedMessage message) {
        if (message.version() < 1 || message.version() > MAX_SUPPORTED_EVENT_VERSION) {
            throw new IllegalStateException("Version de GoodsReceived non supportée : " + message.version());
        }
        StockDtos.EntryRequest entry = new StockDtos.EntryRequest(
                message.productId(),
                message.warehouseId(),
                message.quantity(),
                "Réception achat #" + message.purchaseOrderId(),
                "RECEPTION-" + message.receptionId(),
                null);
        stockService.recordEntry(entry, EVENT_AUTHOR);
        log.info("Stock mis à jour pour la réception {} (produit {}, quantité {})",
                message.receptionId(), message.productReference(), message.quantity());
    }
}
