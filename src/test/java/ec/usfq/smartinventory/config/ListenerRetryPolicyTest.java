package ec.usfq.smartinventory.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.amqp.autoconfigure.RabbitProperties;

class ListenerRetryPolicyTest {

    @Test
    void listenerUsesRandomizedExponentialDelayWithinConfiguredBounds() {
        var properties = new RabbitProperties();
        var settings = properties.getListener().getSimple().getRetry();
        settings.setInitialInterval(Duration.ofSeconds(1));
        settings.setMultiplier(2);
        settings.setMaxInterval(Duration.ofSeconds(10));
        settings.setMaxRetries(2);
        var policy = new RabbitConfig().listenerRetryPolicy(properties);
        var backoff = policy.getBackOff().start();
        long first = backoff.nextBackOff();
        long second = backoff.nextBackOff();
        assertTrue(first >= 1000 && first <= 2000);
        assertTrue(second >= 1000 && second <= 4000);
        assertTrue(backoff.nextBackOff() < 0);
        assertTrue(policy.shouldRetry(new IOException("transient")));
        assertFalse(policy.shouldRetry(new IllegalStateException(new IllegalArgumentException("invalid"))));
    }
}
