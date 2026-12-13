package dev.novera.trainer.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.novera.trainer.tools.ToolExceptions.InvalidToolArgumentsException;
import static dev.novera.trainer.tools.ToolExceptions.MaxStepsExceededException;
import static dev.novera.trainer.tools.ToolExceptions.ToolTransientException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AgentToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void loopStopsAtMaxStepsAndReturnsFinalAnswerOnTheHappyPath() {
        AtomicInteger calls = new AtomicInteger();
        ToolRegistry registry = new ToolRegistry();
        registry.register(schema("ping", Map.of("value", "string"), List.of("value")), args -> {
            calls.incrementAndGet();
            return "pong-" + args.get("value");
        });
        ToolLoop loop = new ToolLoop(new ToolExecutor(registry, 1));

        ScriptedLlm alwaysTool = new ScriptedLlm();
        assertThatThrownBy(() -> loop.run(alwaysTool.always(new ToolCall("ping", Map.of("value", "x"))), "hi", 3))
                .isInstanceOf(MaxStepsExceededException.class);
        assertThat(calls).hasValue(3);

        calls.set(0);
        ScriptedLlm scripted = new ScriptedLlm();
        scripted.enqueue(LlmTurn.tool(new ToolCall("ping", Map.of("value", "x"))));
        scripted.enqueue(LlmTurn.text("done:pong-x"));
        assertThat(loop.run(scripted, "hi", 3)).isEqualTo("done:pong-x");
        assertThat(calls).hasValue(1);
        assertThat(scripted.lastToolMessage()).isEqualTo("ok:pong-x");
    }

    @Test
    void transientErrorsAreRetriedAndInvalidArgumentsAreNot() {
        AtomicInteger calls = new AtomicInteger();
        ToolRegistry registry = new ToolRegistry();
        registry.register(schema("flaky", Map.of("n", "integer"), List.of("n")), args -> {
            int n = calls.incrementAndGet();
            if (n < 3) {
                throw new ToolTransientException("down");
            }
            return "recovered";
        });
        ToolExecutor executor = new ToolExecutor(registry, 3);
        assertThat(executor.execute(new ToolCall("flaky", Map.of("n", 1))).render()).isEqualTo("ok:recovered");
        assertThat(calls).hasValue(3);

        calls.set(0);
        ToolObservation invalid = executor.execute(new ToolCall("flaky", Map.of()));
        assertThat(invalid.ok()).isFalse();
        assertThat(invalid.body()).contains("missing n");
        assertThat(calls).hasValue(0);

        ToolObservation unknown = executor.execute(new ToolCall("nope", Map.of()));
        assertThat(unknown.ok()).isFalse();
        assertThat(unknown.body()).contains("UnknownToolException");
    }

    @Test
    void retriedChargeWithTheSameIdempotencyKeyAppliesOnce() {
        ChargeLedger ledger = new ChargeLedger();
        ledger.timeoutOnce("order-1");
        ToolRegistry registry = new ToolRegistry();
        registry.register(schema("charge", Map.of("idempotencyKey", "string", "amount", "integer"),
                List.of("idempotencyKey", "amount")), args -> ledger.charge(
                (String) args.get("idempotencyKey"),
                ((Number) args.get("amount")).longValue()));
        ToolExecutor executor = new ToolExecutor(registry, 3);
        ToolCall call = new ToolCall("charge", Map.of("idempotencyKey", "order-1", "amount", 500));

        ToolObservation observation = executor.execute(call);

        assertThat(observation.render()).isEqualTo("ok:Receipt[idempotencyKey=order-1, amount=500]");
        assertThat(ledger.applies()).isEqualTo(1);
    }

    @Test
    void registryValidatesJsonSchemaBeforeTheHandler() {
        AtomicInteger calls = new AtomicInteger();
        ToolRegistry registry = new ToolRegistry();
        ToolDefinition definition = schema("get_balance", Map.of("accountId", "string"), List.of("accountId"));
        registry.register(definition, args -> {
            calls.incrementAndGet();
            return "100";
        });

        assertThat(registry.call("get_balance", Map.of("accountId", "42"))).isEqualTo("100");
        assertThatThrownBy(() -> registry.call("get_balance", Map.of("accountId", "42", "extra", true)))
                .isInstanceOf(InvalidToolArgumentsException.class)
                .hasMessageContaining("unexpected");
        assertThatThrownBy(() -> registry.call("get_balance", Map.of("accountId", 42)))
                .isInstanceOf(InvalidToolArgumentsException.class);
        assertThatThrownBy(() -> registry.call("missing", Map.of()))
                .isInstanceOf(ToolExceptions.UnknownToolException.class);
        assertThat(calls).hasValue(1);
        assertThat(registry.list()).containsExactly(definition);
    }

    private ToolDefinition schema(String name, Map<String, String> properties, List<String> required) {
        ObjectNode schema = mapper.createObjectNode();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        ObjectNode props = schema.putObject("properties");
        properties.forEach((key, type) -> props.putObject(key).put("type", type));
        var requiredNode = schema.putArray("required");
        required.forEach(requiredNode::add);
        return new ToolDefinition(name, name, schema);
    }

    private static final class ScriptedLlm implements Llm {
        private final List<LlmTurn> script = new ArrayList<>();
        private int cursor;
        private String lastTool;

        void enqueue(LlmTurn turn) {
            script.add(turn);
        }

        ScriptedLlm always(ToolCall call) {
            return this;
        }

        @Override
        public LlmTurn complete(List<LlmMessage> messages) {
            messages.stream().filter(message -> "tool".equals(message.role())).reduce((a, b) -> b)
                    .ifPresent(message -> lastTool = message.content());
            if (script.isEmpty()) {
                return LlmTurn.tool(new ToolCall("ping", Map.of("value", "x")));
            }
            return script.get(Math.min(cursor++, script.size() - 1));
        }

        String lastToolMessage() {
            return lastTool;
        }
    }
}
