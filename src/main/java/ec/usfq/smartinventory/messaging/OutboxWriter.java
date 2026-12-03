package ec.usfq.smartinventory.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Patron Outbox: escribe el evento en la MISMA transaccion que el cambio de dominio.
 * MANDATORY impide usarlo fuera de una transaccion (sino se perderia la garantia).
 */
@Component
public class OutboxWriter {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final OutboxTracing tracing;
    private final ObservationRegistry observations;

    public OutboxWriter(JdbcTemplate jdbc, ObjectMapper mapper, Clock clock, OutboxTracing tracing,
                        ObservationRegistry observations) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.clock = clock;
        this.tracing = tracing;
        this.observations = observations;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public UUID append(String routingKey, String correlationId, Map<String, Object> payload) {
        UUID eventId = UUID.randomUUID();
        var envelope = new EventEnvelope(eventId, routingKey, 1, clock.instant(),
                correlationId != null ? correlationId : MDC.get("requestId"), "smart-inventory", payload);
        try {
            String body = mapper.writeValueAsString(envelope);
            String context = mapper.writeValueAsString(tracing.capture());
            Observation.createNotStarted("inventory.postgresql.outbox.insert", observations)
                    .lowCardinalityKeyValue("db.system", "postgresql")
                    .observe(() -> jdbc.update("""
                            insert into outbox (id, event_type, routing_key, payload, correlation_id, occurred_at, trace_context)
                            values (?, ?, ?, ?::jsonb, ?, ?, ?::jsonb)""",
                            eventId, routingKey, routingKey, body, envelope.correlationId(),
                            Timestamp.from(envelope.occurredAt()), context));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize event " + routingKey, e);
        }
        return eventId;
    }
}
