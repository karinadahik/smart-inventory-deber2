package ec.usfq.smartinventory.messaging;

import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
class OutboxTracing {

    private final ObjectProvider<Tracer> tracers;
    private final ObjectProvider<Propagator> propagators;

    OutboxTracing(ObjectProvider<Tracer> tracers, ObjectProvider<Propagator> propagators) {
        this.tracers = tracers;
        this.propagators = propagators;
    }

    Map<String, String> capture() {
        var tracer = tracers.getIfAvailable();
        var propagator = propagators.getIfAvailable();
        var headers = new HashMap<String, String>();
        if (tracer != null && propagator != null && tracer.currentSpan() != null) {
            propagator.inject(tracer.currentSpan().context(), headers, Map::put);
        }
        return headers;
    }

    void publish(Map<String, String> headers, Publication operation) throws Exception {
        var tracer = tracers.getIfAvailable();
        var propagator = propagators.getIfAvailable();
        if (headers.isEmpty() || tracer == null || propagator == null) {
            operation.run();
            return;
        }
        var span = propagator.extract(headers, Map::get).name("inventory.outbox.publish").start();
        try (var scope = tracer.withSpan(span)) {
            operation.run();
        } catch (Exception failure) {
            span.error(failure);
            throw failure;
        } finally {
            span.end();
        }
    }

    @FunctionalInterface
    interface Publication {
        void run() throws Exception;
    }
}
