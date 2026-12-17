package com.greenerp.procurement.event;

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
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class RabbitMqConfig {

    public static final String STOCK_EXCHANGE = "green.stock";
    public static final String LOW_STOCK_ROUTING_KEY = "stock.low-stock-detected.v1";
    public static final String LOW_STOCK_QUEUE = "procurement.low-stock";
    public static final String PROCUREMENT_EXCHANGE = "green.procurement";
    public static final String GOODS_RECEIVED_ROUTING_KEY = "procurement.goods-received.v1";
    public static final String DEAD_LETTER_EXCHANGE = "green.dlx";

    private static final String LOW_STOCK_DEAD_LETTER_QUEUE = "procurement.low-stock.dlq";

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
    Queue lowStockQueue() {
        return QueueBuilder.durable(LOW_STOCK_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(LOW_STOCK_DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    Queue lowStockDeadLetterQueue() {
        return QueueBuilder.durable(LOW_STOCK_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Binding lowStockBinding() {
        return BindingBuilder.bind(lowStockQueue()).to(stockExchange()).with(LOW_STOCK_ROUTING_KEY);
    }

    @Bean
    Binding lowStockDeadLetterBinding() {
        return BindingBuilder.bind(lowStockDeadLetterQueue()).to(deadLetterExchange()).with(LOW_STOCK_DEAD_LETTER_QUEUE);
    }

    @Bean
    MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
