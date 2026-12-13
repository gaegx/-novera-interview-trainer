package dev.novera.trainer.tools;

import com.fasterxml.jackson.databind.JsonNode;

/** MCP-style descriptor: name, description, JSON schema for the arguments object. */
public record ToolDefinition(String name, String description, JsonNode inputSchema) {
}
