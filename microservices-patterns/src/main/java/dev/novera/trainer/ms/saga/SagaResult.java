package dev.novera.trainer.ms.saga;

import java.util.List;

public record SagaResult(boolean completed, String failure, List<String> compensatedSteps) {
    public static SagaResult success() {
        return new SagaResult(true, null, List.of());
    }

    public static SagaResult compensated(String failure, List<String> steps) {
        return new SagaResult(false, failure, List.copyOf(steps));
    }
}
