package com.greenerp.sustainability.purchase;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class GoodsReceivedListener {

    private final PurchaseEmissionService service;

    public GoodsReceivedListener(PurchaseEmissionService service) {
        this.service = service;
    }

    @RabbitListener(queues = PurchaseRabbitConfig.GOODS_RECEIVED_QUEUE)
    public void onGoodsReceived(GoodsReceivedMessage message) {
        service.record(message);
    }
}
