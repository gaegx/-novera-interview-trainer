package dev.novera.trainer.rest.idempotency;

public class PaymentNotFoundException extends RuntimeException {
    PaymentNotFoundException(long id) {
        super("payment " + id);
    }
}

