package dev.novera.trainer.ms.saga;

import java.util.ArrayList;
import java.util.List;

/**
 * Упражнение 01 «Оркестратор и компенсации».
 * run выполняет шаги саги и при сбое компенсирует их в обратном порядке.
 * Реализуйте {@code run}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest}.
 *
 * Orchestrated saga: the coordinator runs steps and compensates in reverse on failure.
 */
public final class SagaOrchestrator {
    public SagaResult run(List<SagaStep> steps, SagaContext context) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        List<SagaStep> done = new ArrayList<>();
        try {
            for (SagaStep step : steps) {
                step.execute(context);
                done.add(step);
            }
            return SagaResult.success();
        } catch (RuntimeException failure) {
            List<String> compensations = new ArrayList<>();
            for (int i = done.size() - 1; i >= 0; i--) {
                done.get(i).compensate(context);
                compensations.add(done.get(i).name());
            }
            return SagaResult.compensated(failure.getMessage(), compensations);
        }
    }
}
