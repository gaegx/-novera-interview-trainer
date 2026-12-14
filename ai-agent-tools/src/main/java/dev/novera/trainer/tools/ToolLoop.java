package dev.novera.trainer.tools;

import java.util.ArrayList;
import java.util.List;

import static dev.novera.trainer.tools.ToolExceptions.MaxStepsExceededException;

/**
 * Упражнение 01 «Цикл и предел шагов».
 * run останавливается после maxSteps и на удачном пути возвращает финальный ответ.
 * Реализуйте {@code run}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-agent-tools test -Dtest=AgentToolsTest}.
 *
 * Model proposes a tool call or a final answer. Hard stop after {@code maxSteps} tool calls
 * so a model that always requests tools cannot loop forever.
 */
public final class ToolLoop {
    private final ToolExecutor executor;

    public ToolLoop(ToolExecutor executor) {
        this.executor = executor;
    }

    public String run(Llm llm, String user, int maxSteps) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (maxSteps < 1) {
            throw new IllegalArgumentException("maxSteps");
        }
        List<LlmMessage> messages = new ArrayList<>();
        messages.add(LlmMessage.user(user));
        for (int step = 0; step < maxSteps; step++) {
            LlmTurn turn = llm.complete(messages);
            if (turn.toolCall() == null) {
                return turn.content();
            }
            ToolObservation observation = executor.execute(turn.toolCall());
            messages.add(LlmMessage.tool(observation.render()));
        }
        throw new MaxStepsExceededException(maxSteps);
    }
}
