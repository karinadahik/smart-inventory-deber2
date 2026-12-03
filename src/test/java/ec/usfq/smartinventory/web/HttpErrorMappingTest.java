package ec.usfq.smartinventory.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import ec.usfq.smartinventory.application.InventoryQueryService;
import ec.usfq.smartinventory.application.ReservationService;
import java.nio.file.Path;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Regresion: errores del cliente no deben convertirse en HTTP 500. */
class HttpErrorMappingTest {

    private GlobalExceptionHandler advice() {
        return new GlobalExceptionHandler(new ProblemWriter(new ObjectMapper()));
    }

    private MockMvc mvc() {
        return MockMvcBuilders.standaloneSetup(
                        new InventoryController(mock(InventoryQueryService.class)),
                        new ReservationController(mock(ReservationService.class)))
                .setControllerAdvice(advice())
                .build();
    }

    @Test
    void documentedApiKeyAndScopesMatchTheAuthorizationFilter() throws Exception {
        var api = new YAMLMapper().readTree(Path.of("openapi/openapi.yaml").toFile());
        var scheme = api.path("components").path("securitySchemes").path("ApiKey");
        assertEquals("apiKey", scheme.path("type").asText());
        assertEquals("header", scheme.path("in").asText());
        assertEquals("X-Api-Key", scheme.path("name").asText());
        api.path("paths").fields().forEachRemaining(path ->
                path.getValue().fields().forEachRemaining(operation -> {
                    var declaration = operation.getValue();
                    var security = declaration.has("security") ? declaration.path("security") : api.path("security");
                    assertEquals(1, security.size(), operation.getKey() + " " + path.getKey());
                    assertEquals(0, security.get(0).path("ApiKey").size());
                    assertTrue(security.get(0).has("ApiKey"));
                    String method = operation.getKey().toUpperCase(Locale.ROOT);
                    assertEquals(declaration.path("x-required-scope").asText(),
                            ApiKeyAuthFilter.requiredScope(method, path.getKey()), method + " " + path.getKey());
                }));
    }

    @Test
    void missingStaticOrApiResourceMapsTo404ProblemJson() {
        var response = advice().notFound(
                new NoResourceFoundException(HttpMethod.GET, "api/v1/inventory/noexiste", "/api/v1/inventory/noexiste"));
        assertEquals(404, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("NOT_FOUND", response.getBody().get("code"));
        assertEquals(MediaType.parseMediaType(ProblemWriter.PROBLEM_JSON),
                response.getHeaders().getContentType());
    }

    @Test
    void unsupportedMethodMapsTo405WithAllowHeader() throws Exception {
        mvc().perform(patch("/api/v1/inventory"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void unsupportedContentTypeMapsTo415() throws Exception {
        mvc().perform(post("/api/v1/reservations")
                        .header("Idempotency-Key", "diagnostico-http")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("texto de prueba"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }
}
