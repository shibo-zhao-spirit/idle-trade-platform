package com.campus.trade.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "app.messaging", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OrderMessagingConfig {
    public static final String DELAY_QUEUE = "order.timeout.delay";
    public static final String DEAD_QUEUE = "order.timeout.dead";
    public static final String DEAD_EXCHANGE = "order.timeout.dead.exchange";
    public static final String DEAD_ROUTING_KEY = "order.timeout";
    public static final String NOTIFICATION_QUEUE = "notification.event";
    public static final String NOTIFICATION_DEAD_QUEUE = "notification.event.dead";
    public static final String NOTIFICATION_DEAD_EXCHANGE = "notification.event.dead.exchange";
    public static final String NOTIFICATION_DEAD_ROUTING_KEY = "notification.event.dead";
    @Bean DirectExchange timeoutDeadExchange() { return new DirectExchange(DEAD_EXCHANGE, true, false); }
    @Bean Queue timeoutDeadQueue() { return QueueBuilder.durable(DEAD_QUEUE).build(); }
    @Bean Binding timeoutDeadBinding(Queue timeoutDeadQueue, DirectExchange timeoutDeadExchange) {
        return BindingBuilder.bind(timeoutDeadQueue).to(timeoutDeadExchange).with(DEAD_ROUTING_KEY);
    }
    @Bean Queue timeoutDelayQueue() {
        return QueueBuilder.durable(DELAY_QUEUE).withArgument("x-dead-letter-exchange", DEAD_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DEAD_ROUTING_KEY).build();
    }
    @Bean DirectExchange notificationDeadExchange() { return new DirectExchange(NOTIFICATION_DEAD_EXCHANGE, true, false); }
    @Bean Queue notificationDeadQueue() { return QueueBuilder.durable(NOTIFICATION_DEAD_QUEUE).build(); }
    @Bean Binding notificationDeadBinding(Queue notificationDeadQueue, DirectExchange notificationDeadExchange) {
        return BindingBuilder.bind(notificationDeadQueue).to(notificationDeadExchange).with(NOTIFICATION_DEAD_ROUTING_KEY);
    }
    @Bean Queue notificationQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE).withArgument("x-dead-letter-exchange", NOTIFICATION_DEAD_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", NOTIFICATION_DEAD_ROUTING_KEY).build();
    }
    @Bean SimpleRabbitListenerContainerFactory notificationListenerContainerFactory(ConnectionFactory factory,
            Jackson2JsonMessageConverter converter) {
        SimpleRabbitListenerContainerFactory listenerFactory = new SimpleRabbitListenerContainerFactory();
        listenerFactory.setConnectionFactory(factory);
        listenerFactory.setMessageConverter(converter);
        listenerFactory.setAdviceChain(RetryInterceptorBuilder.stateless().maxAttempts(3)
                .recoverer(new RejectAndDontRequeueRecoverer()).build());
        return listenerFactory;
    }
    @Bean Jackson2JsonMessageConverter rabbitJsonConverter() { return new Jackson2JsonMessageConverter(); }
    @Bean RabbitTemplate rabbitTemplate(org.springframework.amqp.rabbit.connection.ConnectionFactory factory, Jackson2JsonMessageConverter converter) {
        RabbitTemplate template = new RabbitTemplate(factory); template.setMessageConverter(converter); template.setMandatory(true); template.setConfirmCallback((data, ack, cause) -> {}); return template;
    }
}
