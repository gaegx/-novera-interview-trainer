package dev.novera.trainer.tools;

import static dev.novera.trainer.tools.ToolExceptions.InvalidToolArgumentsException;
import static dev.novera.trainer.tools.ToolExceptions.ToolTransientException;
import static dev.novera.trainer.tools.ToolExceptions.UnknownToolException;

/**
 * Упражнение 02 «Ретраи и ошибки аргументов».
 * execute повторяет временные ошибки инструмента и не ретраит неверные аргументы.
 * Реализуйте {@code execute}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-agent-tools test -Dtest=AgentToolsTest}.
 *
 * Retries only transient tool failures. Validation and unknown-tool errors are returned
 * to the model as observations so the loop can recover instead of crashing.
 */
public final class ToolExecutor {
    private final ToolRegistry registry;
    private final int maxAttempts;

    public ToolExecutor(ToolRegistry registry, int maxAttempts) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts");
        }
        this.registry = registry;
        this.maxAttempts = maxAttempts;
    }

    public ToolObservation execute(ToolCall call) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        RuntimeException lastTransient = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                Object value = registry.call(call.name(), call.args());
                return new ToolObservation(true, String.valueOf(value));
            } catch (ToolTransientException ex) {
                lastTransient = ex;
            } catch (InvalidToolArgumentsException | UnknownToolException ex) {
                return new ToolObservation(false, ex.getClass().getSimpleName() + ":" + ex.getMessage());
            }
        }
        return new ToolObservation(false, "transient:" + lastTransient.getMessage());
    }
}
