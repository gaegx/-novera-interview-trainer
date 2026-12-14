package dev.novera.trainer.tools;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.novera.trainer.tools.ToolExceptions.InvalidToolArgumentsException;
import static dev.novera.trainer.tools.ToolExceptions.UnknownToolException;

/**
 * Упражнение 04 «Реестр и JSON Schema».
 * call проверяет аргументы по JSON Schema и только потом зовёт handler.
 * Реализуйте {@code call}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-agent-tools test -Dtest=AgentToolsTest}.
 *
 * Tiny MCP-style registry. Validates arguments against a JSON Schema subset
 * (object, required, primitive types, additionalProperties) before the handler runs.
 * Full MCP Java SDK / everit json-schema is the production equivalent.
 */
public final class ToolRegistry {
    private final Map<String, Registered> tools = new LinkedHashMap<>();

    public void register(ToolDefinition definition, ToolHandler handler) {
        tools.put(definition.name(), new Registered(definition, handler));
    }

    public List<ToolDefinition> list() {
        return tools.values().stream().map(Registered::definition).toList();
    }

    public Object call(String name, Map<String, Object> args) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Registered registered = tools.get(name);
        if (registered == null) {
            throw new UnknownToolException(name);
        }
        validate(registered.definition.inputSchema(), args == null ? Map.of() : args);
        return registered.handler.invoke(args == null ? Map.of() : args);
    }

    static void validate(JsonNode schema, Map<String, Object> args) {
        if (schema == null || !schema.isObject() || !"object".equals(schema.path("type").asText())) {
            throw new InvalidToolArgumentsException("schema must be an object");
        }
        JsonNode required = schema.path("required");
        if (required.isArray()) {
            for (JsonNode name : required) {
                if (!args.containsKey(name.asText())) {
                    throw new InvalidToolArgumentsException("missing " + name.asText());
                }
            }
        }
        boolean allowExtra = schema.path("additionalProperties").asBoolean(false);
        JsonNode properties = schema.path("properties");
        for (String key : args.keySet()) {
            JsonNode property = properties.get(key);
            if (property == null) {
                if (!allowExtra) {
                    throw new InvalidToolArgumentsException("unexpected " + key);
                }
                continue;
            }
            if (!typeMatches(property.path("type").asText(), args.get(key))) {
                throw new InvalidToolArgumentsException("type " + key);
            }
        }
    }

    private static boolean typeMatches(String type, Object value) {
        return switch (type) {
            case "string" -> value instanceof String;
            case "boolean" -> value instanceof Boolean;
            case "integer" -> value instanceof Integer || value instanceof Long;
            case "number" -> value instanceof Number;
            default -> false;
        };
    }

    private record Registered(ToolDefinition definition, ToolHandler handler) {
    }
}
