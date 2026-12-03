package ec.usfq.smartinventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ec.usfq.smartinventory.application.ApiException;
import ec.usfq.smartinventory.application.ReservationService;
import ec.usfq.smartinventory.contract.PayloadSchemas;
import ec.usfq.smartinventory.domain.InsufficientStockException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.View;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.servlet.view.xslt.XsltView;
import org.springframework.web.servlet.view.xslt.XsltViewResolver;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integracion con PostgreSQL real (Testcontainers). Se ejecuta con `mvn verify` (failsafe).
 * El broker se desactiva: aqui se prueba commit/rollback, outbox, idempotencia y concurrencia.
 */
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.outbox.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false",
                "app.security.keys[0].key=dev-ops-key", "app.security.keys[0].client=ops-console",
                "app.security.keys[0].scopes=inventory:read,inventory:receive,replenishment:read,replenishment:approve",
                "app.security.keys[1].key=test-reserver-a", "app.security.keys[1].client=reservation-a",
                "app.security.keys[1].scopes=inventory:reserve",
                "app.security.keys[2].key=test-reserver-b", "app.security.keys[2].client=reservation-b",
                "app.security.keys[2].scopes=inventory:reserve"})
class ReservationFlowIT {

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }

    @Autowired ReservationService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired TestRestTemplate http;
    @Autowired WebApplicationContext webContext;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    @Test
    void productionMvcRoutesExposeNeitherXsltRenderingNorEventStreams() {
        assertTrue(webContext.getBeansOfType(XsltViewResolver.class).isEmpty());
        assertTrue(webContext.getBeansOfType(View.class).values().stream().noneMatch(XsltView.class::isInstance));

        var projectRoutes = mappings.getHandlerMethods().entrySet().stream()
                .filter(entry -> entry.getValue().getBeanType().getPackageName().startsWith("ec.usfq.smartinventory.web"))
                .toList();
        assertTrue(projectRoutes.stream().anyMatch(entry ->
                entry.getKey().getPatternValues().contains("/api/v1/inventory")));
        for (var entry : projectRoutes) {
            var handler = entry.getValue();
            assertTrue(handler.getBeanType().isAnnotationPresent(RestController.class));
            assertTrue(entry.getKey().getPatternValues().stream().allMatch(path -> path.startsWith("/api/v1/")));
            assertTrue(entry.getKey().getProducesCondition().getProducibleMediaTypes().stream()
                    .noneMatch(MediaType.TEXT_EVENT_STREAM::equals));
            assertTrue(!org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter.class
                    .isAssignableFrom(handler.getMethod().getReturnType()));
        }

        var headers = new HttpHeaders();
        headers.set("X-Api-Key", "dev-ops-key");
        headers.setAccept(List.of(MediaType.TEXT_EVENT_STREAM));
        var response = http.exchange("/api/v1/inventory", HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
        assertEquals(406, response.getStatusCode().value());
        var content = response.getHeaders().getContentType();
        assertTrue(content == null || !MediaType.TEXT_EVENT_STREAM.isCompatibleWith(content));
    }

    @Test
    void receivesStockThroughTheContractAndRejectsAnIncompatibleReplay() throws Exception {
        String path = "/api/v1/inventory/receipts";
        String expiry = LocalDate.now(ZoneOffset.UTC).plusDays(45).toString();
        String body = """
                {"sku":"IT-RECEIPT","location":"BOD-T","lotCode":"LIVE","expiresOn":"%s","quantity":11}
                """.formatted(expiry);
        var headers = new HttpHeaders();
        headers.set("X-Api-Key", "test-reserver-a");
        headers.set("Idempotency-Key", "receipt-contract-it");
        headers.setContentType(MediaType.APPLICATION_JSON);
        assertEquals(403, http.postForEntity(path, new HttpEntity<>(body, headers), JsonNode.class).getStatusCode().value());
        headers.set("X-Api-Key", "dev-ops-key");
        var created = http.postForEntity(path, new HttpEntity<>(body, headers), JsonNode.class);
        assertEquals(201, created.getStatusCode().value());
        PayloadSchemas.http(path, "post", "201", "application/json", created.getBody());
        var replay = http.postForEntity(path, new HttpEntity<>(body, headers), JsonNode.class);
        assertEquals(200, replay.getStatusCode().value());
        assertEquals("true", replay.getHeaders().getFirst("Idempotent-Replay"));
        assertEquals(created.getBody().path("receiptId"), replay.getBody().path("receiptId"));
        var conflict = http.postForEntity(path, new HttpEntity<>(body.replace("\"quantity\":11", "\"quantity\":12"), headers), JsonNode.class);
        assertEquals(422, conflict.getStatusCode().value());
        assertEquals(11, inventory("?sku=IT-RECEIPT").path("items").get(0).path("physical").asInt());
        String event = jdbc.queryForObject("""
                select payload::text from outbox where event_type = 'inventory.stock-received'
                  and payload->'payload'->>'receiptId' = ?
                """, String.class, created.getBody().path("receiptId").asText());
        PayloadSchemas.event("stock-received.v1.json", new com.fasterxml.jackson.databind.ObjectMapper().readTree(event));
    }

    @Test
    void updatesDisposableStockThenExposesAndReservesTheReceivedUnits() throws Exception {
        seed("IT-STOCK", 1);
        assertEquals(1, inventory("?sku=IT-STOCK").path("items").get(0).path("available").asInt());
        assertEquals(1, jdbc.update("update batch set physical = physical + 10 where sku = 'IT-STOCK'"));
        assertEquals(11, inventory("?sku=IT-STOCK").path("items").get(0).path("physical").asInt());
        assertEquals(4, service.reserve(cmd("IT-STOCK", "restock-it", 4)).quantity());
        var item = inventory("?sku=IT-STOCK").path("items").get(0);
        assertEquals(4, item.path("reserved").asInt());
        assertEquals(7, item.path("available").asInt());
    }

    @Test
    void httpScopesClientIsolationAndSanitizedErrorsMatchTheDocumentedModel() throws Exception {
        seed("IT-SEC", 10);
        String payload = """
                {"sku":"IT-SEC","location":"BOD-T","quantity":1,"destination":"Order O'Connor"}
                """;
        assertEquals(401, reserveHttp("not-a-test-key", payload).getStatusCode().value());
        assertEquals(403, reserveHttp("dev-ops-key", payload).getStatusCode().value());
        var first = reserveHttp("test-reserver-a", payload);
        var second = reserveHttp("test-reserver-b", payload);
        assertEquals(201, first.getStatusCode().value());
        assertEquals(201, second.getStatusCode().value());
        assertTrue(!first.getBody().path("reservationId").equals(second.getBody().path("reservationId")));
        assertEquals(first.getBody().path("reservationId"),
                reserveHttp("test-reserver-a", payload).getBody().path("reservationId"));
        assertEquals(2, reserved("IT-SEC"));
        assertEquals(2, jdbc.queryForObject("select count(*) from reservation where sku = ? and destination = ?",
                Integer.class, "IT-SEC", "Order O'Connor"));

        var invalid = getInventory("?sku=BAD%2FIDENTIFIER");
        assertEquals(400, invalid.getStatusCode().value());
        assertEquals("nosniff", invalid.getHeaders().getFirst("X-Content-Type-Options"));
        assertEquals("same-origin", invalid.getHeaders().getFirst("Cross-Origin-Resource-Policy"));
        PayloadSchemas.http("/api/v1/inventory", "get", "400", "application/problem+json", invalid.getBody());
        String problem = invalid.getBody().toString();
        assertTrue(!problem.contains("JdbcTemplate") && !problem.contains("test-reserver-a") && !problem.contains("stackTrace"));
        assertEquals(422, reserveHttp("test-reserver-a", payload.replace("\"quantity\":1", "\"quantity\":0"))
                .getStatusCode().value());
    }

    private ResponseEntity<JsonNode> reserveHttp(String key, String body) {
        var headers = new HttpHeaders();
        headers.set("X-Api-Key", key);
        headers.set("Idempotency-Key", "shared-key-it");
        headers.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange("/api/v1/reservations", HttpMethod.POST, new HttpEntity<>(body, headers), JsonNode.class);
    }

    @Test
    void inventoryFiltersPaginationAndErrorsMatchItsHttpContract() throws Exception {
        jdbc.update("""
                insert into batch (sku, location, lot_code, expires_on, physical, reserved) values
                    ('IT-HTTP', 'BOD-T', 'FIRST', current_date + 30, 10, 3),
                    ('IT-HTTP', 'BOD-T', 'LAST', current_date + 60, 20, 0),
                    ('IT-HTTP', 'OTHER', 'FIRST', current_date + 30, 99, 0)
                """);
        var descending = inventory("?sku=IT-HTTP&location=BOD-T&size=1&order=desc");
        assertEquals("LAST", descending.path("items").get(0).path("lotCode").asText());
        assertEquals(2, descending.path("totalItems").asInt());
        var next = inventory("?sku=IT-HTTP&location=BOD-T&size=1&page=1&order=desc");
        assertEquals("FIRST", next.path("items").get(0).path("lotCode").asText());
        var filtered = inventory("?sku=IT-HTTP&location=BOD-T&lot=FIRST");
        assertEquals(1, filtered.path("totalItems").asInt());
        var item = filtered.path("items").get(0);
        assertEquals(10, item.path("physical").asInt());
        assertEquals(3, item.path("reserved").asInt());
        assertEquals(7, item.path("available").asInt());
        assertTrue(inventory("?sku=IT-HTTP&location=BOD-T&lot=ABSENT").path("items").isEmpty());
        for (String query : List.of("?size=0", "?page=-1", "?sort=unknown", "?order=invalid")) {
            var invalid = getInventory(query);
            assertEquals(400, invalid.getStatusCode().value(), query);
            assertTrue(invalid.getHeaders().getContentType().toString().startsWith("application/problem+json"));
            PayloadSchemas.http("/api/v1/inventory", "get", "400", "application/problem+json", invalid.getBody());
        }
    }

    private JsonNode inventory(String query) throws Exception {
        var response = getInventory(query);
        assertEquals(200, response.getStatusCode().value(), query);
        PayloadSchemas.http("/api/v1/inventory", "get", "200", "application/json", response.getBody());
        return response.getBody();
    }

    private ResponseEntity<JsonNode> getInventory(String query) {
        var headers = new HttpHeaders();
        headers.set("X-Api-Key", "dev-ops-key");
        return http.exchange("/api/v1/inventory" + query, HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
    }

    private static ReservationService.Command cmd(String sku, String key, int qty) {
        return new ReservationService.Command("test-client", key, sku, "BOD-T", qty, "PEDIDO-1", "req-" + key);
    }

    private void seed(String sku, int physical) {
        jdbc.update("insert into batch (sku, location, lot_code, expires_on, physical) values (?, 'BOD-T', 'L1', current_date + 30, ?)",
                sku, physical);
    }

    private int reserved(String sku) {
        return jdbc.queryForObject("select coalesce(sum(reserved),0) from batch where sku = ?", Integer.class, sku);
    }

    @Test
    void reservationWritesOutboxInTheSameTransaction() {
        seed("IT-OUTBOX", 10);
        var result = service.reserve(cmd("IT-OUTBOX", "key-outbox-1", 4));
        assertEquals(4, reserved("IT-OUTBOX"));
        int events = jdbc.queryForObject(
                "select count(*) from outbox where routing_key = 'inventory.stock-reserved' and payload->'payload'->>'reservationId' = ?",
                Integer.class, result.reservationId().toString());
        assertEquals(1, events);
    }

    @Test
    void rejectedReservationRollsBackEverything() {
        seed("IT-ROLLBACK", 5);
        int outboxBefore = jdbc.queryForObject("select count(*) from outbox", Integer.class);
        assertThrows(InsufficientStockException.class, () -> service.reserve(cmd("IT-ROLLBACK", "key-rb-0001", 6)));
        assertEquals(0, reserved("IT-ROLLBACK"));
        assertEquals(outboxBefore, jdbc.queryForObject("select count(*) from outbox", Integer.class));
        // la clave de idempotencia tambien se revirtio: el cliente puede reintentar con una cantidad valida
        assertEquals(3, service.reserve(cmd("IT-ROLLBACK", "key-rb-0001", 3)).quantity());
    }

    @Test
    void sameIdempotencyKeyDoesNotDuplicateReservation() {
        seed("IT-IDEM", 10);
        var first = service.reserve(cmd("IT-IDEM", "key-idem-001", 5));
        var second = service.reserve(cmd("IT-IDEM", "key-idem-001", 5));
        assertEquals(first.reservationId(), second.reservationId());
        assertTrue(second.replay());
        assertEquals(5, reserved("IT-IDEM"));
        var ex = assertThrows(ApiException.class, () -> service.reserve(cmd("IT-IDEM", "key-idem-001", 6)));
        assertEquals(422, ex.status());
    }

    @Test
    void concurrentReservationsNeverOversell() throws Exception {
        seed("IT-CONC", 100);
        int threads = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        AtomicInteger ok = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final String key = "key-conc-" + String.format("%03d", i);
            Callable<Object> task = () -> {
                try {
                    service.reserve(cmd("IT-CONC", key, 3));
                    ok.incrementAndGet();
                } catch (InsufficientStockException expected) {
                    // esperado cuando el stock se agota
                }
                return null;
            };
            futures.add(pool.submit(task));
        }
        for (Future<?> f : futures) {
            f.get();
        }
        pool.shutdown();
        assertEquals(33, ok.get(), "100 unidades / 3 por reserva = 33 reservas exitosas");
        assertEquals(99, reserved("IT-CONC"));
    }
}
