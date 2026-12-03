package ec.usfq.smartinventory.contract;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SchemaValidatorsConfig;
import com.networknt.schema.SpecVersion;
import java.io.IOException;
import java.nio.file.Path;

public final class PayloadSchemas {

    private PayloadSchemas() {
    }

    public static void http(String path, String method, String status, String contentType, JsonNode payload)
            throws IOException {
        JsonNode api = new YAMLMapper().readTree(Path.of("openapi/openapi.yaml").toFile());
        JsonNode declared = api.path("paths").path(path).path(method).path("responses").path(status);
        if (declared.has("$ref")) {
            declared = api.at(declared.path("$ref").asText().substring(1));
        }
        validateHttp(api, declared.path("content").path(contentType).path("schema"), payload,
                method + " " + path + " response " + status);
    }

    public static void request(String path, String method, JsonNode payload) throws IOException {
        JsonNode api = new YAMLMapper().readTree(Path.of("openapi/openapi.yaml").toFile());
        JsonNode declared = api.path("paths").path(path).path(method).path("requestBody");
        validateHttp(api, declared.path("content").path("application/json").path("schema"), payload,
                method + " " + path + " request");
    }

    private static void validateHttp(JsonNode api, JsonNode declared, JsonNode payload, String description) {
        assertTrue(declared.isObject(), () -> "No schema for " + description);
        ObjectNode schema = declared.deepCopy();
        schema.set("components", api.path("components").deepCopy());
        expandNullable(schema);
        validate(schema, payload, SpecVersion.VersionFlag.V7);
    }

    private static void expandNullable(JsonNode node) {
        if (node instanceof ObjectNode object && object.path("nullable").asBoolean() && object.path("type").isTextual()) {
            String type = object.path("type").asText();
            object.putArray("type").add(type).add("null");
            if (object.get("enum") instanceof com.fasterxml.jackson.databind.node.ArrayNode values) {
                values.addNull();
            }
        }
        node.elements().forEachRemaining(PayloadSchemas::expandNullable);
    }

    public static void event(String fileName, JsonNode payload) throws IOException {
        JsonNode schema = new ObjectMapper().readTree(Path.of("docs/events", fileName).toFile());
        validate(schema, payload, SpecVersion.VersionFlag.V202012);
    }

    private static void validate(JsonNode schema, JsonNode payload, SpecVersion.VersionFlag version) {
        var config = new SchemaValidatorsConfig();
        config.setFormatAssertionsEnabled(true);
        var violations = JsonSchemaFactory.getInstance(version).getSchema(schema, config).validate(payload);
        assertTrue(violations.isEmpty(), violations::toString);
    }
}
