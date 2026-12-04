package ec.usfq.smartinventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ec.usfq.smartinventory.application.DashboardQueryService;
import ec.usfq.smartinventory.application.ReservationService;
import ec.usfq.smartinventory.config.RabbitConfig;
import ec.usfq.smartinventory.contract.PayloadSchemas;
import ec.usfq.smartinventory.messaging.OutboxWriter;
import io.micrometer.core.instrument.MeterRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.boot.amqp.autoconfigure.RabbitProperties;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@AutoConfigureTestRestTemplate
@Testcontainers
@AutoConfigureMetrics
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.flyway.locations=classpath:db/migration,classpath:db/lab",
        "spring.datasource.hikari.connection-timeout=3000",
        "spring.datasource.hikari.data-source-properties.socketTimeout=3",
        "app.messaging.transaction-timeout-seconds=1"})
class MessagingFlowIT {

    @Container
    static final PostgreSQLContainer DATABASE = new PostgreSQLContainer("postgres:16");

    @Container
    static final GenericContainer<?> BROKER =
            new GenericContainer<>(DockerImageName.parse("rabbitmq:3.13-management")).withExposedPorts(5672)
                    .waitingFor(Wait.forLogMessage(".*Server startup complete.*\\n", 1));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("spring.rabbitmq.host", BROKER::getHost);
        registry.add("spring.rabbitmq.port", () -> BROKER.getMappedPort(5672));
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired RabbitTemplate rabbit;
    @Autowired ObjectMapper mapper;
    @Autowired ReservationService reservations;
    @Autowired OutboxWriter outbox;
    @Autowired TransactionTemplate transactions;
    @Autowired MeterRegistry metrics;
    @Autowired DashboardQueryService dashboard;
    @Autowired RabbitProperties rabbitProperties;
    @Autowired TestRestTemplate http;
    @Autowired Clock clock;

    @Test
    void routesSuggestionLifecycleAndAppliesDuplicateStockEventOnlyOnce() throws Exception {
        var reservation = reservations.reserve(new ReservationService.Command(
                "it", "broker-replenishment", "SKU-2002", "BOD-UIO", 10, "ORDER-IT", "broker-flow"));
        var opened = receiveSuggestion(RabbitConfig.SUGGESTION_OPENED);
        PayloadSchemas.event("suggestion-opened.v1.json", opened);
        UUID suggestion = UUID.fromString(opened.path("payload").path("suggestionId").asText());
        var headers = new HttpHeaders();
        headers.set("X-Api-Key", "dev-ops-key");
        var request = new HttpEntity<>(headers);
        String suggestions = "/api/v1/replenishment/suggestions";
        var listed = http.exchange(suggestions + "?sku=SKU-2002&status=OPEN&limit=1",
                HttpMethod.GET, request, JsonNode.class);
        assertEquals(200, listed.getStatusCode().value());
        PayloadSchemas.http(suggestions, "get", "200", "application/json", listed.getBody());
        assertEquals(suggestion.toString(), listed.getBody().get(0).path("id").asText());
        var approval = http.exchange(suggestions + "/" + suggestion + "/approve",
                HttpMethod.POST, request, JsonNode.class);
        assertEquals(200, approval.getStatusCode().value());
        PayloadSchemas.http(suggestions + "/{id}/approve", "post", "200", "application/json", approval.getBody());
        var replayedApproval = http.exchange(suggestions + "/" + suggestion + "/approve",
                HttpMethod.POST, request, JsonNode.class);
        assertEquals(409, replayedApproval.getStatusCode().value());
        PayloadSchemas.http(suggestions + "/{id}/approve", "post", "409",
                "application/problem+json", replayedApproval.getBody());
        assertEquals("INVALID_TRANSITION", replayedApproval.getBody().path("code").asText());
        var approved = receiveSuggestion(RabbitConfig.SUGGESTION_APPROVED);
        PayloadSchemas.event("suggestion-approved.v1.json", approved);
        assertEquals(suggestion.toString(), approved.path("payload").path("suggestionId").asText());
        await(() -> count("select count(*) from dashboard_view where last_reservation_id = ?", reservation.reservationId()) == 1);
        String dashboardPath = "/api/v1/dashboard/inventory";
        var projected = http.exchange(dashboardPath, HttpMethod.GET, request, JsonNode.class);
        assertEquals(200, projected.getStatusCode().value());
        PayloadSchemas.http(dashboardPath, "get", "200", "application/json", projected.getBody());
        assertTrue(StreamSupport.stream(projected.getBody().path("items").spliterator(), false).anyMatch(item ->
                reservation.reservationId().toString().equals(item.path("lastReservationId").asText())
                        && "STOCK_RESERVED".equals(item.path("inventoryFulfillmentMilestone").asText())));

        String json = jdbc.queryForObject("""
                select payload::text from outbox where routing_key = ?
                  and payload->'payload'->>'reservationId' = ?
                """, String.class, RabbitConfig.STOCK_RESERVED, reservation.reservationId().toString());
        PayloadSchemas.event("stock-reserved.v1.json", mapper.readTree(json));
        MessageProperties properties = new MessageProperties();
        properties.setMessageId("dedup-probe");
        Message duplicate = new Message(json.getBytes(StandardCharsets.UTF_8), properties);
        rabbit.send(RabbitConfig.EVENTS_EXCHANGE, RabbitConfig.STOCK_RESERVED, duplicate);
        rabbit.send(RabbitConfig.EVENTS_EXCHANGE, RabbitConfig.STOCK_RESERVED, duplicate);
        await(() -> duplicates("dashboard") >= 2 && duplicates("replenishment") >= 2);
        assertEquals(1, count("select reservations_count from dashboard_view where sku = ?", "SKU-2002"));
        assertEquals(1, count("select count(*) from replenishment_suggestion where sku = ?", "SKU-2002"));
    }

    @Test
    void retriesARealDatabaseFailureAndDeadLettersAnInvalidMessage() throws Exception {
        var retries = metrics.counter("smartinventory.messaging.listener.retries");
        double retriesBefore = retries.count();
        await(() -> rabbit.execute(channel -> channel.queueDeclarePassive(RabbitConfig.DASHBOARD_Q).getConsumerCount()) >= 2
                && rabbit.execute(channel -> channel.queueDeclarePassive(RabbitConfig.REPLENISHMENT_Q).getConsumerCount()) >= 2);
        assertEquals(10, rabbitProperties.getListener().getSimple().getPrefetch());
        jdbc.execute("create sequence it_dashboard_attempt");
        jdbc.execute("""
                create function it_fail_dashboard_once() returns trigger language plpgsql as $$
                begin
                    if new.sku = 'SKU-1001' and nextval('it_dashboard_attempt') = 1 then
                        perform pg_sleep(2);
                    end if;
                    return new;
                end $$;
                """);
        jdbc.execute("""
                create trigger it_fail_dashboard_once before insert on dashboard_view
                for each row execute function it_fail_dashboard_once()
                """);
        var reservation = reservations.reserve(new ReservationService.Command(
                "it", "broker-retry", "SKU-1001", "BOD-UIO", 35, "ORDER-RETRY", "broker-retry"));
        assertEquals(java.util.List.of("L-B", "L-A"),
                reservation.lines().stream().map(ReservationService.Line::lotCode).toList());
        await(() -> count("select count(*) from dashboard_view where last_reservation_id = ?", reservation.reservationId()) == 1);
        assertEquals(2, count("select last_value from it_dashboard_attempt"));
        await(() -> retries.count() == retriesBefore + 1);
        var scrape = http.getForEntity("/actuator/prometheus", String.class);
        assertEquals(200, scrape.getStatusCode().value());
        var retrySamples = scrape.getBody().lines()
                .filter(line -> line.startsWith("smartinventory_messaging_listener_retries_total"))
                .toList();
        assertTrue(retrySamples.stream().anyMatch(line -> {
            var sample = line.split("\\s+");
            return sample.length > 1 && Double.parseDouble(sample[1]) == retries.count();
        }), retrySamples::toString);
        assertEquals(1, count("select reservations_count from dashboard_view where sku = ?", "SKU-1001"));
        var view = dashboard.current();
        var row = view.items().stream().filter(item -> reservation.reservationId().equals(item.lastReservationId()))
                .findFirst().orElseThrow();
        assertEquals(reservation.status(), row.lastStatus());
        assertEquals("ORDER-RETRY", row.destination());
        assertEquals("STOCK_RESERVED", row.inventoryFulfillmentMilestone());
        assertTrue(row.dataAgeMs() >= 0);
        assertTrue(row.processingDelayMs() >= 0);
        assertTrue(!row.stale());
        assertTrue(view.processingFailuresSinceStart() >= 1);
        var staleSince = OffsetDateTime.ofInstant(clock.instant().minusSeconds(120), ZoneOffset.UTC);
        jdbc.update("update dashboard_view set last_updated_at = ? where sku = 'SKU-1001'", staleSince);
        var stale = dashboard.current().items().stream().filter(item -> item.sku().equals("SKU-1001")).findFirst().orElseThrow();
        assertTrue(stale.stale());
        assertTrue(stale.dataAgeMs() >= 120_000);

        MessageProperties properties = new MessageProperties();
        properties.setMessageId("invalid-dashboard-probe");
        rabbit.send("", RabbitConfig.DASHBOARD_Q,
                new Message("invalid json".getBytes(StandardCharsets.UTF_8), properties));
        Message dead = rabbit.receive(RabbitConfig.DLQ, 15_000);
        assertNotNull(dead);
        assertEquals("invalid-dashboard-probe", dead.getMessageProperties().getMessageId());
        assertEquals(retriesBefore + 1, retries.count());
        assertTrue(dead.getMessageProperties().getHeaders().containsKey("x-death"));
    }

    @Test
    void exhaustsRetriesThenReplaysOnlyTheFailedConsumerAndReconcilesStock() throws Exception {
        seed("IT-DLQ");
        jdbc.execute("create sequence it_dlq_attempt");
        jdbc.execute("""
                create function it_fail_dashboard_dlq() returns trigger language plpgsql as $$
                begin
                    if new.sku = 'IT-DLQ' then
                        perform nextval('it_dlq_attempt');
                        raise exception 'Intentional persistent test failure';
                    end if;
                    return new;
                end $$;
                """);
        jdbc.execute("""
                create trigger it_fail_dashboard_dlq before insert on dashboard_view
                for each row execute function it_fail_dashboard_dlq()
                """);
        var result = reservations.reserve(command("IT-DLQ", "dlq-replay-case"));
        await(() -> rabbit.execute(channel -> channel.messageCount(RabbitConfig.DLQ)) == 1);
        assertEquals(3, count("select last_value from it_dlq_attempt"));
        assertEquals(0, count("select count(*) from dashboard_view where sku = 'IT-DLQ'"));

        jdbc.execute("drop trigger it_fail_dashboard_dlq on dashboard_view");
        double previousDuplicates = duplicates("dashboard");
        Message replay = inspectAndReplay(result.reservationId());
        UUID eventId = UUID.fromString(replay.getMessageProperties().getMessageId());
        rabbit.send("", RabbitConfig.DASHBOARD_Q, replay);
        await(() -> duplicates("dashboard") > previousDuplicates
                && count("select count(*) from dashboard_view where last_reservation_id = ?", result.reservationId()) == 1);
        assertEquals(1, count("select reservations_count from dashboard_view where sku = 'IT-DLQ'"));
        assertEquals(2, count("select sum(quantity) from reservation_line where reservation_id = ?", result.reservationId()));
        assertEquals(2, count("select reserved from batch where sku = 'IT-DLQ'"));
        assertEquals(1, count("select count(*) from processed_event where consumer = 'dashboard' and event_id = ?",
                eventId));
        await(() -> rabbit.execute(channel -> channel.messageCount(RabbitConfig.DASHBOARD_Q)) == 0);
        long remainingDeadLetters = rabbit.execute(channel -> channel.messageCount(RabbitConfig.DLQ));
        assertEquals(0L, remainingDeadLetters);
    }

    private Message inspectAndReplay(UUID reservationId) {
        return rabbit.execute(channel -> {
            var dead = channel.basicGet(RabbitConfig.DLQ, false);
            assertNotNull(dead);
            long tag = dead.getEnvelope().getDeliveryTag();
            boolean acknowledged = false;
            try {
                var envelope = mapper.readTree(dead.getBody());
                PayloadSchemas.event("stock-reserved.v1.json", envelope);
                assertEquals(reservationId.toString(), envelope.at("/payload/reservationId").asText());
                String eventId = envelope.path("eventId").asText();
                assertEquals(eventId, dead.getProps().getMessageId());
                var headers = dead.getProps().getHeaders();
                var deaths = (java.util.List<?>) headers.get("x-death");
                var death = (Map<?, ?>) deaths.getFirst();
                assertEquals(RabbitConfig.DASHBOARD_Q, death.get("queue").toString());
                assertEquals("rejected", death.get("reason").toString());
                var properties = new MessageProperties();
                properties.setMessageId(eventId);
                properties.setCorrelationId(envelope.path("correlationId").asText());
                properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                var replay = new Message(dead.getBody(), properties);
                var confirm = new CorrelationData(UUID.randomUUID().toString());
                rabbit.send("", RabbitConfig.DASHBOARD_Q, replay, confirm);
                assertTrue(confirm.getFuture().get(5, TimeUnit.SECONDS).isAck());
                assertTrue(confirm.getReturned() == null);
                channel.basicAck(tag, false);
                acknowledged = true;
                return replay;
            } finally {
                if (!acknowledged) {
                    channel.basicNack(tag, false, true);
                }
            }
        });
    }

    @Test
    void recoversAfterPostgresStopsRespondingAndAfterRabbitStops() throws Exception {
        seed("IT-OUTAGE");
        var command = new ReservationService.Command(
                "fulfillment", "outage-demo-case", "IT-OUTAGE", "IT", 2, "ORDER-OUTAGE", "outage-demo-case");
        var docker = DATABASE.getDockerClient();
        docker.pauseContainerCmd(DATABASE.getContainerId()).exec();
        try {
            var headers = new HttpHeaders();
            headers.set("X-Api-Key", "dev-fulfillment-key");
            headers.set("Idempotency-Key", command.idempotencyKey());
            headers.setContentType(MediaType.APPLICATION_JSON);
            var response = http.postForEntity("/api/v1/reservations", new HttpEntity<>(
                    Map.of("sku", command.sku(), "location", command.location(), "quantity", command.quantity(),
                            "destination", command.destination()), headers), com.fasterxml.jackson.databind.JsonNode.class);
            assertEquals(503, response.getStatusCode().value());
            assertEquals("5", response.getHeaders().getFirst("Retry-After"));
            PayloadSchemas.http("/api/v1/reservations", "post", "503", "application/problem+json", response.getBody());
        } finally {
            docker.unpauseContainerCmd(DATABASE.getContainerId()).exec();
        }
        await(() -> count("select physical from batch where sku = 'IT-OUTAGE'") == 10);
        assertEquals(0, count("select count(*) from reservation where sku = 'IT-OUTAGE'"));
        assertEquals(0, count("select count(*) from idempotency_key where key = ?", "fulfillment:" + command.idempotencyKey()));

        assertEquals(0, BROKER.execInContainer("rabbitmqctl", "stop_app").getExitCode());
        ReservationService.Result result;
        try {
            result = reservations.reserve(command);
            assertEquals(1, count("""
                    select count(*) from outbox where published_at is null
                      and payload->'payload'->>'reservationId' = ?
                    """, result.reservationId().toString()));
        } finally {
            assertEquals(0, BROKER.execInContainer("rabbitmqctl", "start_app").getExitCode());
        }
        await(() -> count("select count(*) from dashboard_view where last_reservation_id = ?", result.reservationId()) == 1);
        assertEquals(1, count("select count(*) from reservation where sku = 'IT-OUTAGE'"));
        assertEquals(2, count("select reserved from batch where sku = 'IT-OUTAGE'"));
    }

    private void seed(String sku) {
        jdbc.update("insert into batch (sku, location, lot_code, expires_on, physical) values (?, 'IT', 'LIVE', current_date + 30, 10)", sku);
    }

    private static ReservationService.Command command(String sku, String id) {
        return new ReservationService.Command("it", id, sku, "IT", 2, "ORDER-" + sku, id);
    }

    @Test
    void retainsAnUnroutedEventAndPublishesItAfterBindingExists() throws Exception {
        String route = "integration.route-not-yet-bound";
        UUID id = transactions.execute(status -> outbox.append(route, "it-unrouted", Map.of()));
        String queue = rabbit.execute(channel -> channel.queueDeclare().getQueue());
        await(() -> count("select count(*) from outbox where id = ? and published_at is null", id) == 1);
        Thread.sleep(1200);
        assertEquals(1, count("select count(*) from outbox where id = ? and published_at is null", id));
        rabbit.execute(channel -> {
            channel.queueBind(queue, RabbitConfig.EVENTS_EXCHANGE, route);
            return null;
        });
        Message delivered = rabbit.receive(queue, 15_000);
        assertNotNull(delivered);
        assertEquals(id.toString(), delivered.getMessageProperties().getMessageId());
        await(() -> count("select count(*) from outbox where id = ? and published_at is not null", id) == 1);
    }

    private com.fasterxml.jackson.databind.JsonNode receiveSuggestion(String eventType) throws Exception {
        Message delivered = rabbit.receive(RabbitConfig.REPLENISHMENT_SUBSCRIBER_Q, 15_000);
        assertNotNull(delivered);
        var event = mapper.readTree(delivered.getBody());
        assertEquals(eventType, event.path("eventType").asText());
        assertEquals(1, event.path("schemaVersion").asInt());
        return event;
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    private double duplicates(String consumer) {
        var counter = metrics.find("smartinventory.messaging.duplicates").tag("consumer", consumer).counter();
        return counter == null ? 0 : counter.count();
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "Condition was not reached within 15 seconds");
            Thread.sleep(100);
        }
    }
}
