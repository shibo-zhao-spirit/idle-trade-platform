package com.campus.trade.service;

import com.campus.trade.config.OrderMessagingConfig;
import com.campus.trade.entity.LocalMessage;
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
                long orderId = ((Number) body.get("orderId")).longValue();
                org.springframework.amqp.rabbit.connection.CorrelationData correlation = new org.springframework.amqp.rabbit.connection.CorrelationData("local-message-" + message.getId());
                rabbit.convertAndSend("", OrderMessagingConfig.DELAY_QUEUE, Map.of("orderId", orderId), m -> {
                    m.getMessageProperties().setExpiration(Duration.ofMinutes(timeoutMinutes).toMillis() + ""); return m;
                }, correlation);
                org.springframework.amqp.rabbit.connection.CorrelationData.Confirm confirm = correlation.getFuture().get(5, java.util.concurrent.TimeUnit.SECONDS);
                if (!confirm.isAck()) throw new IllegalStateException("RabbitMQ rejected message: " + confirm.getReason());
                messages.markSent(message.getId());
            } catch (Exception e) {
                log.error("Failed to publish local message: messageId={}", message.getId(), e);
                messages.incrementRetry(message.getId());
            }
        }
    }
}
