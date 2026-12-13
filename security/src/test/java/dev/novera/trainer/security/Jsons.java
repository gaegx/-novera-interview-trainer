package dev.novera.trainer.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

final class Jsons {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private Jsons() {
    }

    static String text(String json, String field) {
        try {
            JsonNode node = MAPPER.readTree(json);
            return node.get(field).asText();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
