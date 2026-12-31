package io.github.fjgtalampas.dasurvia;

import static org.assertj.core.api.Assertions.assertThat;

import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** Reads api/openapi.yaml and checks that real requests and answers match it. */
public final class ApiContract {

    private static final JsonNode FILE = new YAMLMapper().readTree(Path.of("../api/openapi.yaml").toFile());
    private static final SchemaRegistry SCHEMAS = SchemaRegistry.withDefaultDialect(
            SpecificationVersion.DRAFT_2020_12,
            builder -> builder.schemaRegistryConfig(
                    SchemaRegistryConfig.builder().formatAssertionsEnabled(true).build()));

    private ApiContract() {}

    /** Every operation with its parameters, such as {@code GET /api/v1/things [branch, slug]}. */
    public static Set<String> operations() {
        var operations = new TreeSet<String>();
        FILE.get("paths").properties().forEach(path -> path.getValue().properties().forEach(operation -> {
            var names = new TreeSet<String>();
            operation.getValue().get("parameters").forEach(parameter -> names.add(
                    resolve(parameter).get("name").asString()));
            operations.add(operation.getKey().toUpperCase() + " " + path.getKey() + " " + names);
        }));
        return operations;
    }

    public static void checkAnswer(String method, String path, int status, String contentType, String body) {
        var answer = operation(method, path).get("responses").get(String.valueOf(status));
        assertThat(answer).as("the contract doesn't mention %s for %s %s: %s", status, method, path, body).isNotNull();
        var content = resolve(answer).get("content").properties().iterator().next();
        assertThat(contentType).startsWith(content.getKey());
        checkBody(content.getValue().get("schema"), body);
    }

    public static void checkRequest(String method, String path, String body) {
        checkBody(operation(method, path).at("/requestBody/content/application~1json/schema"), body);
    }

    private static JsonNode operation(String method, String path) {
        return FILE.get("paths").get(path).get(method.toLowerCase());
    }

    private static JsonNode resolve(JsonNode node) {
        return node.has("$ref") ? FILE.at(node.get("$ref").asString().substring(1)) : node;
    }

    private static void checkBody(JsonNode schema, String body) {
        var complete = (ObjectNode) schema.deepCopy();
        complete.set("components", FILE.get("components"));
        assertThat(SCHEMAS.getSchema(complete).validate(body, InputFormat.JSON)).as(body).isEmpty();
    }
}
