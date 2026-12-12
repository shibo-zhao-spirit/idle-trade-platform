package com.campus.trade.service;

import com.campus.trade.config.OrderMessagingConfig;
import com.campus.trade.entity.NotificationEvent;
import com.campus.trade.mapper.NotificationMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(prefix = "app.messaging", name = "enabled", havingValue = "true", matchIfMissing = true)
public class NotificationConsumer {
    private final NotificationMapper notifications;

    public NotificationConsumer(NotificationMapper notifications) { this.notifications = notifications; }

    @RabbitListener(queues = OrderMessagingConfig.NOTIFICATION_QUEUE, containerFactory = "notificationListenerContainerFactory")
    @Transactional
    public void onNotification(NotificationEvent event) {
        if (event == null || event.eventId() == null || event.eventId().isBlank()) {
            throw new IllegalArgumentException("Notification eventId is required");
        }
        try {
            notifications.insert(NotificationService.toNotification(event));
        } catch (DuplicateKeyException alreadyConsumed) {
            // The event may have been committed before the publisher lost its confirmation; acknowledge the redelivery.
        }
    }
}
