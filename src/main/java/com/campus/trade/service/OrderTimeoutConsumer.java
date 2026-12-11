package com.campus.trade.service;

import com.campus.trade.config.OrderMessagingConfig;
import java.util.Map;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBean(ConnectionFactory.class)
public class OrderTimeoutConsumer {
    private final OrderService orders;
    public OrderTimeoutConsumer(OrderService orders) { this.orders = orders; }
    @RabbitListener(queues = OrderMessagingConfig.DEAD_QUEUE)
    public void onTimeout(Map<String, Object> message) {
        Object id = message.get("orderId"); if (id instanceof Number number) orders.closeTimedOut(number.longValue());
    }
}
