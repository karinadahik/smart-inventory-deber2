package ec.usfq.smartinventory.application;

import io.micrometer.core.instrument.MeterRegistry;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** US-04: expone la hora de ultima actualizacion, el retraso de procesamiento y si el dato esta "stale". */
@Service
public class DashboardQueryService {

    public record Row(String sku, int availableNow, int reservationsCount, UUID lastReservationId,
                      String lastStatus, Instant lastEventAt, Instant lastUpdatedAt,
                      long processingDelayMs, boolean stale, long dataAgeMs, String destination,
                      String inventoryFulfillmentMilestone, UUID orderId, String orderInventoryStatus) {
    }

    public record Receipt(UUID receiptId, String sku, int quantity, Instant updatedAt) {
    }

    public record View(Instant generatedAt, List<Row> items, long processingFailuresSinceStart, List<Receipt> stockReceipts) {
    }

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final long staleSeconds;
    private final MeterRegistry metrics;

    public DashboardQueryService(JdbcTemplate jdbc, Clock clock, @Value("${app.dashboard.stale-seconds}") long staleSeconds,
                                 MeterRegistry metrics) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.staleSeconds = staleSeconds;
        this.metrics = metrics;
    }

    public View current() {
        Instant now = clock.instant();
        List<Row> rows = jdbc.query("""
                select d.sku, d.reservations_count, d.last_reservation_id, d.last_status, d.last_event_at,
                       d.last_updated_at, o.destination, o.id as order_id, o.inventory_status,
                       coalesce((select sum(b.physical - b.reserved) from batch b where b.sku = d.sku), 0) as available
                from dashboard_view d
                left join inventory_order o on o.id = d.last_reservation_id
                order by d.last_updated_at desc""",
                (rs, i) -> {
                    Instant eventAt = rs.getTimestamp("last_event_at").toInstant();
                    Instant updatedAt = rs.getTimestamp("last_updated_at").toInstant();
                    long age = Math.max(0, Duration.between(updatedAt, now).toMillis());
                    String destination = rs.getString("destination");
                    return new Row(rs.getString("sku"), rs.getInt("available"), rs.getInt("reservations_count"),
                            rs.getObject("last_reservation_id", UUID.class), rs.getString("last_status"),
                            eventAt, updatedAt, Duration.between(eventAt, updatedAt).toMillis(),
                            age > Duration.ofSeconds(staleSeconds).toMillis(), age, destination,
                            rs.getString("inventory_status") != null ? rs.getString("inventory_status") : "UNKNOWN",
                            rs.getObject("order_id", UUID.class), rs.getString("inventory_status"));
                });
        var failures = metrics.find("smartinventory.dashboard.processing.failures").counter();
        List<Receipt> receipts = jdbc.query("""
                select r.id, r.sku, r.quantity, d.updated_at
                from dashboard_receipt d join stock_receipt r on r.id = d.receipt_id
                order by d.updated_at desc, r.id limit 50
                """, (rs, i) -> new Receipt(rs.getObject("id", UUID.class), rs.getString("sku"),
                rs.getInt("quantity"), rs.getTimestamp("updated_at").toInstant()));
        return new View(now, rows, failures == null ? 0 : (long) failures.count(), receipts);
    }
}
