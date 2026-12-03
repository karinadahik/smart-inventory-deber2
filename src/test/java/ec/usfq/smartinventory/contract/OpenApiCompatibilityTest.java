package ec.usfq.smartinventory.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OpenApiCompatibilityTest {

    private static final String BASELINE = "6161a9f4d9af61dba21d15d403139ed11492bf4d";
    private static final Set<String> DOCUMENTATION = Set.of(
            "description", "summary", "example", "examples", "externalDocs");
    private static final Set<String> ADDITIVE_MAPS = Set.of(
            "paths", "responses", "headers", "properties", "schemas", "securitySchemes", "content");

    @Test
    void preservesPublishedV1OperationsAndFields() throws Exception {
        var yaml = new YAMLMapper();
        JsonNode before = yaml.readTree(published("openapi/openapi.yaml"));
        JsonNode after = yaml.readTree(Path.of("openapi/openapi.yaml").toFile());
        assertCompatible(before.path("paths"), after.path("paths"), "/paths", "paths");
        for (String section : Set.of("schemas", "securitySchemes", "responses")) {
            assertCompatible(before.path("components").path(section), after.path("components").path(section),
                    "/components/" + section, section);
        }
    }

    @Test
    void preservesPublishedEventEnvelopesAndPayloads() throws Exception {
        var json = new ObjectMapper();
        for (String name : Set.of("stock-reserved", "suggestion-opened", "suggestion-approved")) {
            String path = "docs/events/" + name + ".v1.json";
            assertCompatible(json.readTree(published(path)), json.readTree(Path.of(path).toFile()), path, "");
        }
    }

    @Test
    void rejectsRemovedHttpOperationsAndChangedEventRequirements() throws Exception {
        var yaml = new YAMLMapper();
        JsonNode baseline = yaml.readTree(published("openapi/openapi.yaml")).path("paths");
        ObjectNode changed = baseline.deepCopy();
        changed.remove("/api/v1/reservations");
        var removed = assertThrows(AssertionError.class, () -> assertCompatible(baseline, changed, "/paths", "paths"));
        assertTrue(removed.getMessage().contains("/paths//api/v1/reservations"));

        var json = new ObjectMapper();
        JsonNode event = json.readTree(published("docs/events/stock-reserved.v1.json"));
        JsonNode incompatible = event.deepCopy();
        ((ObjectNode) incompatible.path("properties").path("payload")).putArray("required").add("newMandatoryField");
        var required = assertThrows(AssertionError.class,
                () -> assertCompatible(event, incompatible, "/stock-reserved", ""));
        assertTrue(required.getMessage().contains("/properties/payload/required"));
    }

    private static byte[] published(String path) throws Exception {
        var process = new ProcessBuilder("git", "show", BASELINE + ":" + path)
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        byte[] source;
        try (var stdout = process.getInputStream()) {
            source = stdout.readAllBytes();
        }
        assertEquals(0, process.waitFor(), "Fetch the full Git history to check the v1 baseline");
        return source;
    }

    private static void assertCompatible(JsonNode before, JsonNode after, String pointer, String key) {
        assertFalse(after.isMissingNode(), () -> "Removed v1 entry: " + pointer);
        if (!before.isObject()) {
            assertEquals(before, after, () -> "Changed v1 constraint or list: " + pointer);
            return;
        }
        assertTrue(after.isObject(), () -> "Changed v1 object: " + pointer);
        before.fields().forEachRemaining(field -> {
            String name = field.getKey();
            if (!DOCUMENTATION.contains(name)) {
                assertCompatible(field.getValue(), after.path(name), pointer + "/" + name, name);
            }
        });
        if (!ADDITIVE_MAPS.contains(key)) {
            after.fieldNames().forEachRemaining(name ->
                    assertTrue(before.has(name) || DOCUMENTATION.contains(name),
                            () -> "New v1 constraint: " + pointer + "/" + name));
        }
    }
}
