package ec.usfq.smartinventory.config;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.amqp.RabbitProperties;
import org.springframework.boot.autoconfigure.amqp.RabbitRetryTemplateCustomizer;
import org.springframework.retry.backoff.ExponentialRandomBackOffPolicy;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.test.util.ReflectionTestUtils;

class ListenerRetryPolicyTest {

    @Test
    void listenerUsesRandomizedExponentialDelayWithinConfiguredBounds() {
        var properties = new RabbitProperties();
        var settings = properties.getListener().getSimple().getRetry();
        settings.setInitialInterval(Duration.ofSeconds(1));
        settings.setMultiplier(2);
        settings.setMaxInterval(Duration.ofSeconds(10));
        var template = new RetryTemplate();
        var metrics = new SimpleMeterRegistry();
        new RabbitConfig().listenerRetry(properties, metrics)
                .customize(RabbitRetryTemplateCustomizer.Target.LISTENER, template);
        metrics.close();
        var policy = assertInstanceOf(ExponentialRandomBackOffPolicy.class,
                ReflectionTestUtils.getField(template, "backOffPolicy"));
        var waits = new ArrayList<Long>();
        policy.setSleeper(waits::add);
        var context = policy.start(null);
        policy.backOff(context);
        policy.backOff(context);
        assertTrue(waits.get(0) >= 1000 && waits.get(0) < 2000);
        assertTrue(waits.get(1) >= 2000 && waits.get(1) < 4000);
    }
}
