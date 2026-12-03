package ec.usfq.smartinventory.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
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
        var process = new ProcessBuilder("git", "show", BASELINE + ":openapi/openapi.yaml")
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        byte[] source;
        try (var stdout = process.getInputStream()) {
            source = stdout.readAllBytes();
        }
        assertEquals(0, process.waitFor(), "Fetch the full Git history to check the v1 baseline");
        var yaml = new YAMLMapper();
        JsonNode before = yaml.readTree(source);
        JsonNode after = yaml.readTree(Path.of("openapi/openapi.yaml").toFile());
        assertCompatible(before.path("paths"), after.path("paths"), "/paths", "paths");
        for (String section : Set.of("schemas", "securitySchemes", "responses")) {
            assertCompatible(before.path("components").path(section), after.path("components").path(section),
                    "/components/" + section, section);
        }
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
