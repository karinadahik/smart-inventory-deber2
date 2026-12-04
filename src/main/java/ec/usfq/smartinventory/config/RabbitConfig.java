package ec.usfq.smartinventory.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.amqp.autoconfigure.RabbitProperties;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.aop.ProxyMethodInvocation;
import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.boot.amqp.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryListener;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryState;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.core.retry.Retryable;

/**
 * Topologia: exchange topic -> colas por consumidor -> DLX -> DLQ.
 * Un mensaje rechazado tras agotar reintentos (spring.rabbitmq.listener.simple.retry) va a inventory.dlq.
 */
@Configuration
public class RabbitConfig {

    public static final String EVENTS_EXCHANGE = "smartinventory.events";
    public static final String DLX = "inventory.dlx";
    public static final String DLQ = "inventory.dlq";
    public static final String DASHBOARD_Q = "dashboard.q";
    public static final String REPLENISHMENT_Q = "replenishment.q";
    public static final String REPLENISHMENT_SUBSCRIBER_Q = "replenishment.integration.q";
    public static final String STOCK_RESERVED = "inventory.stock-reserved";
    public static final String STOCK_RECEIVED = "inventory.stock-received";
    public static final String SUGGESTION_OPENED = "replenishment.suggestion-opened";
    public static final String SUGGESTION_APPROVED = "replenishment.suggestion-approved";

    private static final long DLQ_RETENTION_MS = 7L * 24 * 3600 * 1000;

    @Bean
    SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory,
            RabbitProperties properties, MeterRegistry metrics) {
        var factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        var settings = properties.getListener().getSimple().getRetry();
        if (settings.isEnabled()) {
            factory.setAdviceChain(retryAdvice(listenerRetryPolicy(properties), metrics));
        }
        return factory;
    }

    RetryPolicy listenerRetryPolicy(RabbitProperties properties) {
        var settings = properties.getListener().getSimple().getRetry();
        return RetryPolicy.builder()
                .maxRetries(settings.getMaxRetries())
                .delay(settings.getInitialInterval())
                .jitter(settings.getInitialInterval())
                .multiplier(settings.getMultiplier())
                .maxDelay(settings.getMaxInterval())
                .excludes(JsonProcessingException.class, IllegalArgumentException.class)
                .build();
    }

    private MethodInterceptor retryAdvice(RetryPolicy policy, MeterRegistry metrics) {
        var failures = metrics.counter("smartinventory.messaging.listener.failures");
        var retries = metrics.counter("smartinventory.messaging.listener.retries");
        var template = new RetryTemplate(policy);
        template.setRetryListener(new RetryListener() {
            @Override
            public void beforeRetry(RetryPolicy configuredPolicy, Retryable<?> operation, RetryState state) {
                retries.increment();
            }
        });
        return invocation -> {
            var proxy = (ProxyMethodInvocation) invocation;
            try {
                return template.execute(() -> {
                    try {
                        return proxy.invocableClone().proceed();
                    } catch (Throwable failure) {
                        failures.increment();
                        throw failure;
                    }
                });
            } catch (RetryException exhausted) {
                throw new AmqpRejectAndDontRequeueException("Listener retry exhausted", exhausted.getCause());
            }
        };
    }

    @Bean TopicExchange eventsExchange() { return new TopicExchange(EVENTS_EXCHANGE, true, false); }

    @Bean DirectExchange deadLetterExchange() { return new DirectExchange(DLX, true, false); }

    @Bean Queue deadLetterQueue() {
        return QueueBuilder.durable(DLQ).withArguments(Map.of("x-message-ttl", DLQ_RETENTION_MS)).build();
    }

    @Bean Queue dashboardQueue() {
        return QueueBuilder.durable(DASHBOARD_Q).deadLetterExchange(DLX).deadLetterRoutingKey("dead").build();
    }

    @Bean Queue replenishmentQueue() {
        return QueueBuilder.durable(REPLENISHMENT_Q).deadLetterExchange(DLX).deadLetterRoutingKey("dead").build();
    }

    @Bean Binding dlqBinding() { return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with("dead"); }

    @Bean Binding dashboardBinding() {
        // Cada consumidor tiene su propia cola: uno lento o caido no afecta al otro
        return BindingBuilder.bind(dashboardQueue()).to(eventsExchange()).with(STOCK_RESERVED);
    }

    @Bean Binding replenishmentBinding() {
        return BindingBuilder.bind(replenishmentQueue()).to(eventsExchange()).with(STOCK_RESERVED);
    }

    @Bean Binding dashboardReceiptBinding() {
        return BindingBuilder.bind(dashboardQueue()).to(eventsExchange()).with(STOCK_RECEIVED);
    }

    // Durable delivery boundary for a purchasing integration that consumes suggestion events.
    @Bean Queue replenishmentSubscriberQueue() {
        return QueueBuilder.durable(REPLENISHMENT_SUBSCRIBER_Q)
                .withArgument("x-message-ttl", DLQ_RETENTION_MS).build();
    }

    @Bean Binding suggestionOpenedBinding() {
        return BindingBuilder.bind(replenishmentSubscriberQueue()).to(eventsExchange()).with(SUGGESTION_OPENED);
    }

    @Bean Binding suggestionApprovedBinding() {
        return BindingBuilder.bind(replenishmentSubscriberQueue()).to(eventsExchange()).with(SUGGESTION_APPROVED);
    }
}
