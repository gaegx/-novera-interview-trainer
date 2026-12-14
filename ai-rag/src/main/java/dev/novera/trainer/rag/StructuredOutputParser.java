package dev.novera.trainer.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Упражнение 05 «JSON модели и один ремонт».
 * parse принимает JSON решения и чинит сломанный ответ модели один раз.
 * Реализуйте {@code parse}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-rag test -Dtest=RagTest}.
 */
public final class StructuredOutputParser {
    private static final Set<String> DECISIONS = Set.of("APPROVE", "DECLINE", "REVIEW");
    private final ObjectMapper mapper = new ObjectMapper();

    public PaymentDecision parse(String json) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        JsonNode node;
        try {
            node = mapper.readTree(json);
        } catch (Exception ex) {
            throw new InvalidModelOutputException("$");
        }
        if (node == null || !node.isObject()) {
            throw new InvalidModelOutputException("$");
        }
        String decision = node.path("decision").asText("");
        if (!DECISIONS.contains(decision)) {
            throw new InvalidModelOutputException("$.decision");
        }
        if (!node.has("amount") || !node.get("amount").isNumber()) {
            throw new InvalidModelOutputException("$.amount");
        }
        BigDecimal amount = node.get("amount").decimalValue();
        if (amount.signum() < 0 || amount.scale() > 2) {
            throw new InvalidModelOutputException("$.amount");
        }
        JsonNode reasonsNode = node.get("reasons");
        if (reasonsNode != null && !reasonsNode.isArray()) {
            throw new InvalidModelOutputException("$.reasons");
        }
        List<String> reasons = new ArrayList<>();
        if (reasonsNode != null) {
            reasonsNode.forEach(item -> reasons.add(item.asText()));
        }
        if ("DECLINE".equals(decision) && reasons.isEmpty()) {
            throw new InvalidModelOutputException("$.reasons");
        }
        return new PaymentDecision(decision, amount, List.copyOf(reasons));
    }

    public PaymentDecision complete(FakeLlm llm, String prompt) {
        String first = llm.complete(prompt);
        try {
            return parse(first);
        } catch (InvalidModelOutputException ex) {
            return parse(llm.complete(prompt + "\nFix JSON: " + ex.getMessage()));
        }
    }

    public interface FakeLlm {
        String complete(String prompt);
    }

    public record PaymentDecision(String decision, BigDecimal amount, List<String> reasons) {
    }

    public static final class InvalidModelOutputException extends RuntimeException {
        public InvalidModelOutputException(String path) {
            super(path);
        }
    }
}
