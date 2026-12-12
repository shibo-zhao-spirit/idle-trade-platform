package com.campus.trade;

import com.campus.trade.config.OrderMessagingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class OrderMessagingConfigTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(RabbitAutoConfiguration.class))
            .withUserConfiguration(OrderMessagingConfig.class, ConnectionFactoryConfiguration.class);

    @Test
    void declaresTimeoutQueuesAndRabbitTemplateWithoutConnecting() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasBean("timeoutDelayQueue");
            assertThat(context).hasBean("timeoutDeadQueue");
            assertThat(context).hasBean("notificationQueue");
            assertThat(context).hasBean("notificationDeadQueue");
            assertThat(context).hasBean("notificationDeadBinding");
            assertThat(context).hasBean("notificationListenerContainerFactory");
            assertThat(context).hasSingleBean(RabbitTemplate.class);
            assertThat(context).hasSingleBean(ConnectionFactory.class);
            assertThat(context.getBean("timeoutDelayQueue", Queue.class).getName())
                    .isEqualTo(OrderMessagingConfig.DELAY_QUEUE);
            assertThat(context.getBean("timeoutDeadQueue", Queue.class).getName())
                    .isEqualTo(OrderMessagingConfig.DEAD_QUEUE);
            Queue notificationQueue = context.getBean("notificationQueue", Queue.class);
            assertThat(notificationQueue.getName()).isEqualTo(OrderMessagingConfig.NOTIFICATION_QUEUE);
            assertThat(notificationQueue.isDurable()).isTrue();
            assertThat(notificationQueue.getArguments()).containsEntry("x-dead-letter-exchange", OrderMessagingConfig.NOTIFICATION_DEAD_EXCHANGE)
                    .containsEntry("x-dead-letter-routing-key", OrderMessagingConfig.NOTIFICATION_DEAD_ROUTING_KEY);
            assertThat(context.getBean("notificationDeadQueue", Queue.class).getName()).isEqualTo(OrderMessagingConfig.NOTIFICATION_DEAD_QUEUE);
            assertThat(context.getBean("notificationDeadBinding", Binding.class).getRoutingKey()).isEqualTo(OrderMessagingConfig.NOTIFICATION_DEAD_ROUTING_KEY);
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class ConnectionFactoryConfiguration {
        @Bean
        ConnectionFactory connectionFactory() {
            return new CachingConnectionFactory("localhost");
        }
    }
}
