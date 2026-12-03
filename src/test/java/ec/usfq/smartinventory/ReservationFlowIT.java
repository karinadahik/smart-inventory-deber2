package ec.usfq.smartinventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ec.usfq.smartinventory.application.ApiException;
import ec.usfq.smartinventory.application.ReservationService;
import ec.usfq.smartinventory.contract.PayloadSchemas;
import ec.usfq.smartinventory.domain.InsufficientStockException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import java.util.ArrayList;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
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
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integracion con PostgreSQL real (Testcontainers). Se ejecuta con `mvn verify` (failsafe).
 * El broker se desactiva: aqui se prueba commit/rollback, outbox, idempotencia y concurrencia.
 */
@AutoConfigureTestRestTemplate
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.outbox.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false",
                "app.security.keys[0].key=dev-ops-key", "app.security.keys[0].client=ops-console",
                "app.security.keys[0].scopes=inventory:read,inventory:receive,replenishment:read,replenishment:approve",
                "app.security.keys[1].key=test-reserver-a", "app.security.keys[1].client=reservation-a",
                "app.security.keys[1].scopes=inventory:reserve",
                "app.security.keys[2].key=test-reserver-b", "app.security.keys[2].client=reservation-b",
                "app.security.keys[2].scopes=inventory:reserve",
                "app.security.keys[3].key=test-rate-reader", "app.security.keys[3].client=rate-reader",
                "app.security.keys[3].scopes=inventory:read"})
class ReservationFlowIT {

    @Container
    static PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16");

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
    void swaggerServesTheVersionedContractAndItsRoutesMatchSpring() throws Exception {
        var swagger = http.getForEntity("/v3/api-docs/swagger-config", JsonNode.class);
        assertEquals(200, swagger.getStatusCode().value());
        assertEquals("/contracts/openapi.yaml", swagger.getBody().path("url").asText());
        var served = http.getForEntity(swagger.getBody().path("url").asText(), String.class);
        assertEquals(200, served.getStatusCode().value());
        assertEquals(Files.readString(Path.of("openapi/openapi.yaml")).lines().toList(),
                served.getBody().lines().toList());
        JsonNode api = new YAMLMapper().readTree(served.getBody());
        assertEquals("/", api.path("servers").get(0).path("url").asText());
        Set<String> documented = new HashSet<>();
        api.path("paths").fields().forEachRemaining(path ->
                path.getValue().fieldNames().forEachRemaining(method -> documented.add(method + " " + path.getKey())));
        Set<String> mapped = new HashSet<>();
        mappings.getHandlerMethods().keySet().forEach(route -> route.getPatternValues().stream()
                .filter(path -> path.startsWith("/api/v1/"))
                .forEach(path -> route.getMethodsCondition().getMethods()
                        .forEach(method -> mapped.add(method.name().toLowerCase(java.util.Locale.ROOT) + " " + path))));
        assertEquals(documented, mapped);
    }

    @Test
    void everyContractOperationReturnsCorrelatedProblemsForAuthenticationAndScope() throws Exception {
        var contract = new YAMLMapper().readTree(Path.of("openapi/openapi.yaml").toFile());
        var paths = contract.path("paths").fields();
        while (paths.hasNext()) {
            var path = paths.next();
            var methods = path.getValue().fields();
            while (methods.hasNext()) {
                var operation = methods.next();
                var method = HttpMethod.valueOf(operation.getKey().toUpperCase(java.util.Locale.ROOT));
                String uri = path.getKey().replace("{id}", "10000000-0000-4000-8000-000000000001");
                var headers = new HttpHeaders();
                headers.set("X-Request-Id", "contract-auth-problem");
                var missing = http.exchange(uri, method, new HttpEntity<>(headers), JsonNode.class);
                assertHttpProblem(path.getKey(), operation.getKey(), missing, 401, "UNAUTHENTICATED");
                assertTrue(missing.getHeaders().getFirst("WWW-Authenticate").startsWith("ApiKey"));
                String scope = operation.getValue().path("x-required-scope").asText();
                headers.set("X-Api-Key", "inventory:reserve".equals(scope) ? "dev-ops-key" : "test-reserver-a");
                var forbidden = http.exchange(uri, method, new HttpEntity<>(headers), JsonNode.class);
                assertHttpProblem(path.getKey(), operation.getKey(), forbidden, 403, "FORBIDDEN");
            }
        }
    }

    @Test
    void rateLimitedHttpResponseMatchesTheProblemContract() throws Exception {
        String path = "/api/v1/inventory";
        var headers = new HttpHeaders();
        headers.set("X-Api-Key", "test-rate-reader");
        headers.set("X-Request-Id", "rate-limit-contract");
        var request = new HttpEntity<>(headers);
        for (int attempt = 0; attempt < 50; attempt++) {
            var response = http.exchange(path, HttpMethod.GET, request, JsonNode.class);
            int status = response.getStatusCode().value();
            if (status == 429) {
                assertTrue(MediaType.APPLICATION_PROBLEM_JSON.isCompatibleWith(response.getHeaders().getContentType()));
                assertTrue(Integer.parseInt(response.getHeaders().getFirst("Retry-After")) > 0);
                var body = response.getBody();
                PayloadSchemas.http(path, "get", "429", "application/problem+json", body);
                assertEquals(429, body.path("status").asInt());
                assertEquals("RATE_LIMITED", body.path("code").asText());
                assertEquals("rate-limit-contract", body.path("requestId").asText());
                assertTrue(!body.toString().contains("test-rate-reader"));
                return;
            }
            assertEquals(200, status);
        }
        throw new AssertionError("The controlled burst never reached the HTTP rate limit");
    }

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
        PayloadSchemas.request(path, "post", new ObjectMapper().readTree(body));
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
        PayloadSchemas.request("/api/v1/reservations", "post", new ObjectMapper().readTree(payload));
        assertReservationProblem(reserveHttp("not-a-test-key", payload), 401, "UNAUTHENTICATED");
        assertReservationProblem(reserveHttp("dev-ops-key", payload), 403, "FORBIDDEN");
        var first = reserveHttp("test-reserver-a", payload);
        var second = reserveHttp("test-reserver-b", payload);
        assertEquals(201, first.getStatusCode().value());
        assertEquals(201, second.getStatusCode().value());
        PayloadSchemas.http("/api/v1/reservations", "post", "201", "application/json", first.getBody());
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
        var badQuantity = reserveHttp("test-reserver-a", payload.replace("\"quantity\":1", "\"quantity\":0"));
        assertReservationProblem(badQuantity, 422, "VALIDATION_FAILED");
        assertEquals("quantity", badQuantity.getBody().path("errors").get(0).path("field").asText());
        assertTrue(!badQuantity.getBody().path("errors").get(0).path("message").asText().isBlank());
        assertReservationProblem(reserveHttp("test-reserver-a", "{"), 400, "MALFORMED_REQUEST");
        var conflict = payload.replace("IT-SEC", "IT-SEC-CONFLICT").replace("\"quantity\":1", "\"quantity\":11");
        seed("IT-SEC-CONFLICT", 10);
        assertReservationProblem(reserveHttp("test-reserver-a", conflict, "conflict-key-it"), 409, "INSUFFICIENT_STOCK");
    }

    @Test
    void replenishmentValidationAndMissingSuggestionReturnCorrelatedProblems() throws Exception {
        String listPath = "/api/v1/replenishment/suggestions";
        String approvalPath = listPath + "/{id}/approve";
        var headers = new HttpHeaders();
        headers.set("X-Api-Key", "dev-ops-key");
        var request = new HttpEntity<Void>(headers);

        assertHttpProblem(listPath, "get", http.exchange(listPath + "?limit=0",
                HttpMethod.GET, request, JsonNode.class), 400, "INVALID_PARAMETER");
        assertHttpProblem(approvalPath, "post", http.exchange(approvalPath,
                HttpMethod.POST, request, JsonNode.class, "invalid-id"), 400, "MALFORMED_REQUEST");
        assertHttpProblem(approvalPath, "post", http.exchange(approvalPath,
                HttpMethod.POST, request, JsonNode.class, java.util.UUID.randomUUID()), 404, "NOT_FOUND");
    }

    private void assertReservationProblem(ResponseEntity<JsonNode> response, int status, String code) throws Exception {
        assertHttpProblem("/api/v1/reservations", "post", response, status, code);
    }

    private static void assertHttpProblem(String path, String method, ResponseEntity<JsonNode> response,
                                          int status, String code) throws Exception {
        assertEquals(status, response.getStatusCode().value());
        assertTrue(MediaType.APPLICATION_PROBLEM_JSON.isCompatibleWith(response.getHeaders().getContentType()));
        var body = response.getBody();
        PayloadSchemas.http(path, method, Integer.toString(status), "application/problem+json", body);
        assertEquals(status, body.path("status").asInt());
        assertEquals(code, body.path("code").asText());
        assertTrue(!body.path("detail").asText().isBlank());
        assertTrue(!body.path("requestId").asText().isBlank());
        assertEquals(response.getHeaders().getFirst("X-Request-Id"), body.path("requestId").asText());
        assertTrue(!body.toString().contains("test-reserver-a") && !body.toString().contains("stackTrace"));
    }

    private ResponseEntity<JsonNode> reserveHttp(String key, String body) {
        return reserveHttp(key, body, "shared-key-it");
    }

    private ResponseEntity<JsonNode> reserveHttp(String key, String body, String idempotencyKey) {
        var headers = new HttpHeaders();
        headers.set("X-Api-Key", key);
        headers.set("Idempotency-Key", idempotencyKey);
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
