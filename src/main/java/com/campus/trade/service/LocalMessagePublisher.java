package com.campus.trade.service;

import com.campus.trade.config.OrderMessagingConfig;
import com.campus.trade.entity.LocalMessage;
import com.campus.trade.entity.NotificationEvent;
import com.campus.trade.mapper.LocalMessageMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.Map;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class LocalMessagePublisher {
    private static final Logger log = LoggerFactory.getLogger(LocalMessagePublisher.class);
    private final LocalMessageMapper messages;
    private final ObjectProvider<RabbitTemplate> rabbitProvider;
    private final ObjectMapper json;
    private final long timeoutMinutes;
    public LocalMessagePublisher(LocalMessageMapper messages, ObjectProvider<RabbitTemplate> rabbitProvider, ObjectMapper json,
                                 @org.springframework.beans.factory.annotation.Value("${app.order.timeout-minutes:15}") long timeoutMinutes) {
        this.messages=messages; this.rabbitProvider=rabbitProvider; this.json=json; this.timeoutMinutes=timeoutMinutes;
    }

    @Scheduled(fixedDelayString = "${app.order.message-poll-ms:1000}")
    public void publishPending() {
        RabbitTemplate rabbit = rabbitProvider.getIfAvailable(); if (rabbit == null) return;
        for (LocalMessage message : messages.pending(100)) {
            try {
                Map<?, ?> body = json.readValue(message.getMessageBody(), Map.class);
                org.springframework.amqp.rabbit.connection.CorrelationData correlation = new org.springframework.amqp.rabbit.connection.CorrelationData("local-message-" + message.getId());
                if ("ORDER_TIMEOUT".equals(message.getBusinessType())) {
                    long orderId = ((Number) body.get("orderId")).longValue();
                    rabbit.convertAndSend("", OrderMessagingConfig.DELAY_QUEUE, Map.of("orderId", orderId), m -> {
                        m.getMessageProperties().setExpiration(Duration.ofMinutes(timeoutMinutes).toMillis() + ""); return m;
                    }, correlation);
                } else if ("NOTIFICATION".equals(message.getBusinessType())) {
                    NotificationEvent event = json.readValue(message.getMessageBody(), NotificationEvent.class);
                    rabbit.convertAndSend("", OrderMessagingConfig.NOTIFICATION_QUEUE, event, m -> m, correlation);
                } else {
                    throw new IllegalArgumentException("Unsupported local message businessType: " + message.getBusinessType());
                }
                org.springframework.amqp.rabbit.connection.CorrelationData.Confirm confirm = correlation.getFuture().get(5, java.util.concurrent.TimeUnit.SECONDS);
                if (!confirm.isAck()) throw new IllegalStateException("RabbitMQ rejected message: " + confirm.getReason());
                if (correlation.getReturned() != null) throw new IllegalStateException("RabbitMQ returned unroutable message: " + correlation.getReturned().getReplyText());
                messages.markSent(message.getId());
            } catch (Exception e) {
                log.error("Failed to publish local message: messageId={}", message.getId(), e);
                messages.incrementRetry(message.getId());
            }
        }
    }
}
