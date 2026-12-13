package dev.novera.trainer.rest.idempotency;

public class IdempotencyConflictException extends RuntimeException {
    IdempotencyConflictException(String key) {
        super(key);
    }
}

