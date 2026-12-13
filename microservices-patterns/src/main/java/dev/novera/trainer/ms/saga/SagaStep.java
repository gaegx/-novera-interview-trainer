package dev.novera.trainer.ms.saga;

public interface SagaStep {
    String name();

    void execute(SagaContext context);

    void compensate(SagaContext context);
}
