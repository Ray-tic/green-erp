package com.greenerp.core.event;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String STOCK_EXCHANGE = "green.stock";
    public static final String LOW_STOCK_ROUTING_KEY = "stock.low-stock-detected.v1";
    public static final String PROCUREMENT_EXCHANGE = "green.procurement";
    public static final String GOODS_RECEIVED_ROUTING_KEY = "procurement.goods-received.v1";
    public static final String GOODS_RECEIVED_QUEUE = "core.goods-received";
    public static final String DEAD_LETTER_EXCHANGE = "green.dlx";

    private static final String GOODS_RECEIVED_DEAD_LETTER_QUEUE = "core.goods-received.dlq";

    @Bean
    TopicExchange stockExchange() {
        return new TopicExchange(STOCK_EXCHANGE, true, false);
    }

    @Bean
    TopicExchange procurementExchange() {
        return new TopicExchange(PROCUREMENT_EXCHANGE, true, false);
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    Queue goodsReceivedQueue() {
        return QueueBuilder.durable(GOODS_RECEIVED_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(GOODS_RECEIVED_DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    Queue goodsReceivedDeadLetterQueue() {
        return QueueBuilder.durable(GOODS_RECEIVED_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Binding goodsReceivedBinding() {
        return BindingBuilder.bind(goodsReceivedQueue()).to(procurementExchange()).with(GOODS_RECEIVED_ROUTING_KEY);
    }

    @Bean
    Binding goodsReceivedDeadLetterBinding() {
        return BindingBuilder.bind(goodsReceivedDeadLetterQueue()).to(deadLetterExchange())
                .with(GOODS_RECEIVED_DEAD_LETTER_QUEUE);
    }

    @Bean
    MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
