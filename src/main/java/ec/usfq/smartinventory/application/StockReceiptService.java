package ec.usfq.smartinventory.application;

import ec.usfq.smartinventory.config.RabbitConfig;
import ec.usfq.smartinventory.messaging.OutboxWriter;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StockReceiptService {

    public record Stock(String sku, String location, String lotCode, LocalDate expiresOn, int quantity) {
    }

    public record Result(UUID receiptId, Stock stock, boolean replay) {
    }

    private final JdbcTemplate jdbc;
    private final OutboxWriter outbox;
    private final Clock clock;

    public StockReceiptService(JdbcTemplate jdbc, OutboxWriter outbox, Clock clock) {
        this.jdbc = jdbc;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public Result receive(String client, String key, Stock stock, String correlationId) {
        UUID id = UUID.randomUUID();
        int inserted = jdbc.update("""
                insert into stock_receipt (id, client_id, request_key, sku, location, lot_code, expires_on, quantity)
                values (?, ?, ?, ?, ?, ?, ?, ?) on conflict (client_id, request_key) do nothing
                """, id, client, key, stock.sku(), stock.location(), stock.lotCode(), stock.expiresOn(), stock.quantity());
        if (inserted == 0) {
            var saved = jdbc.queryForObject("""
                    select id, sku, location, lot_code, expires_on, quantity from stock_receipt
                    where client_id = ? and request_key = ?
                    """, (rs, i) -> new Result(rs.getObject("id", UUID.class),
                    new Stock(rs.getString("sku"), rs.getString("location"), rs.getString("lot_code"),
                            rs.getObject("expires_on", LocalDate.class), rs.getInt("quantity")), true), client, key);
            if (!saved.stock().equals(stock)) {
                throw new ApiException(422, "IDEMPOTENCY_KEY_REUSED", "Idempotency-Key was used with a different receipt");
            }
            return saved;
        }
        if (stock.expiresOn().isBefore(LocalDate.now(clock))) {
            throw new ApiException(422, "EXPIRED_STOCK", "Receipt expiry is before today");
        }
        int updated = jdbc.update("""
                insert into batch (sku, location, lot_code, expires_on, physical) values (?, ?, ?, ?, ?)
                on conflict (sku, location, lot_code) do update set physical = batch.physical + excluded.physical
                where batch.expires_on = excluded.expires_on
                  and batch.physical <= 2147483647 - excluded.physical
                """, stock.sku(), stock.location(), stock.lotCode(), stock.expiresOn(), stock.quantity());
        if (updated == 0) {
            throw ApiException.conflict("LOT_CONFLICT", "Lot expiry differs or lot capacity would be exceeded");
        }
        outbox.append(RabbitConfig.STOCK_RECEIVED, correlationId,
                Map.of("receiptId", id.toString(), "sku", stock.sku(), "quantity", stock.quantity()));
        return new Result(id, stock, false);
    }
}
