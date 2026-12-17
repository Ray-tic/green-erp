package com.greenerp.procurement.event;

import com.greenerp.procurement.request.PurchaseRequestService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class LowStockListener {

    private final PurchaseRequestService purchaseRequestService;

    public LowStockListener(PurchaseRequestService purchaseRequestService) {
        this.purchaseRequestService = purchaseRequestService;
    }

    @RabbitListener(queues = RabbitMqConfig.LOW_STOCK_QUEUE)
    public void onLowStockDetected(LowStockDetectedMessage message) {
        purchaseRequestService.createFromLowStock(message);
    }
}
