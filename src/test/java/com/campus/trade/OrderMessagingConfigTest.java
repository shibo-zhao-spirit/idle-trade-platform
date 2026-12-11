package com.campus.trade;

import com.campus.trade.config.OrderMessagingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Queue;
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
            assertThat(context).hasSingleBean(RabbitTemplate.class);
            assertThat(context).hasSingleBean(ConnectionFactory.class);
            assertThat(context.getBean("timeoutDelayQueue", Queue.class).getName())
                    .isEqualTo(OrderMessagingConfig.DELAY_QUEUE);
            assertThat(context.getBean("timeoutDeadQueue", Queue.class).getName())
                    .isEqualTo(OrderMessagingConfig.DEAD_QUEUE);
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
