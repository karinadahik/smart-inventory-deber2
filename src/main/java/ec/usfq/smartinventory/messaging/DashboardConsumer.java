package ec.usfq.smartinventory.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import ec.usfq.smartinventory.config.RabbitConfig;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** US-04: mantiene dashboard_view. Un JSON invalido o un error persistente agota reintentos y termina en DLQ. */
@Component
public class DashboardConsumer {

    private static final Logger log = LoggerFactory.getLogger(DashboardConsumer.class);
    static final String NAME = "dashboard";

    private final ObjectMapper mapper;
    private final JdbcTemplate jdbc;
    private final ProcessedEvents processed;
    private final Counter failures;
    private final Timer processingDelay;
    private final ObservationRegistry observations;
    private final Clock clock;

    public DashboardConsumer(ObjectMapper mapper, JdbcTemplate jdbc, ProcessedEvents processed, MeterRegistry metrics,
                             ObservationRegistry observations, Clock clock) {
        this.mapper = mapper;
        this.jdbc = jdbc;
        this.processed = processed;
        this.failures = metrics.counter("smartinventory.dashboard.processing.failures");
        this.processingDelay = metrics.timer("smartinventory.dashboard.processing.delay");
        this.observations = observations;
        this.clock = clock;
    }

    @RabbitListener(queues = RabbitConfig.DASHBOARD_Q)
    @Transactional(timeoutString = "${app.messaging.transaction-timeout-seconds:5}")
    public void onMessage(Message message) throws IOException {
        try {
            EventEnvelope e = mapper.readValue(new String(message.getBody(), StandardCharsets.UTF_8), EventEnvelope.class);
            MDC.put("requestId", e.correlationId());
            MDC.put("correlationId", e.correlationId());
            if (!processed.firstTime(NAME, e.eventId())) {
                log.info("duplicate event {} ignored", e.eventId());
                return;
            }
            if (RabbitConfig.STOCK_RECEIVED.equals(e.eventType())) {
                Observation.createNotStarted("inventory.postgresql.dashboard.receipt", observations)
                        .lowCardinalityKeyValue("db.system", "postgresql")
                        .observe(() -> jdbc.update("insert into dashboard_receipt (receipt_id) values (?) on conflict do nothing",
                                UUID.fromString((String) e.payload().get("receiptId"))));
                recordDelay(e);
                log.info("dashboard updated from stock receipt {}", e.payload().get("receiptId"));
                return;
            }
            String sku = (String) e.payload().get("sku");
            UUID reservationId = UUID.fromString((String) e.payload().get("reservationId"));
            String status = jdbc.queryForObject(
                    "select status from reservation where id = ? and sku = ?", String.class, reservationId, sku);
            jdbc.update("""
                    insert into dashboard_view (sku, reservations_count, last_reservation_id, last_status,
                                                last_event_at, last_updated_at)
                    values (?, 1, ?, ?, ?, now())
                    on conflict (sku) do update set
                        reservations_count  = dashboard_view.reservations_count + 1,
                        last_reservation_id = case when excluded.last_event_at >= dashboard_view.last_event_at
                                                  then excluded.last_reservation_id else dashboard_view.last_reservation_id end,
                        last_status         = case when excluded.last_event_at >= dashboard_view.last_event_at
                                                  then excluded.last_status else dashboard_view.last_status end,
                        last_event_at       = greatest(excluded.last_event_at, dashboard_view.last_event_at),
                        last_updated_at     = case when excluded.last_event_at >= dashboard_view.last_event_at
                                                  then excluded.last_updated_at else dashboard_view.last_updated_at end""",
                    sku, reservationId, status, Timestamp.from(e.occurredAt()));
            log.info("dashboard updated for sku {}", sku);
            recordDelay(e);
        } catch (IOException | RuntimeException failure) {
            failures.increment();
            throw failure;
        } finally {
            MDC.remove("requestId");
            MDC.remove("correlationId");
        }
    }

    private void recordDelay(EventEnvelope event) {
        Duration delay = Duration.between(event.occurredAt(), clock.instant());
        if (!delay.isNegative()) {
            processingDelay.record(delay);
        }
    }
}
