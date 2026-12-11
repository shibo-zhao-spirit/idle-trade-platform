package com.campus.trade.service;

import com.campus.trade.config.OrderMessagingConfig;
import java.util.Map;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.messaging", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OrderTimeoutConsumer {
    private static final Logger log = LoggerFactory.getLogger(OrderTimeoutConsumer.class);
    private final OrderService orders;
    public OrderTimeoutConsumer(OrderService orders) { this.orders = orders; }
    @RabbitListener(queues = OrderMessagingConfig.DEAD_QUEUE)
    public void onTimeout(Map<String, Object> message) {
        Object id = message.get("orderId");
        if (id instanceof Number number) {
            long orderId = number.longValue();
            boolean closed = orders.closeTimedOut(orderId);
            log.info("Processed order timeout message: orderId={}, closed={}", orderId, closed);
        }
    }
}
