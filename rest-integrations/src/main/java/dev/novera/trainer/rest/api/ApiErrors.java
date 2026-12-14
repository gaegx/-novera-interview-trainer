package dev.novera.trainer.rest.api;

import dev.novera.trainer.rest.idempotency.IdempotencyConflictException;
import dev.novera.trainer.rest.idempotency.PaymentNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Упражнение 04 «RFC 7807».
 * notFound отдаёт ошибку как ProblemDetail (RFC 7807).
 * Реализуйте {@code notFound}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Заглушки {@code UnsupportedOperationException("exercise")} нет: {@code conflict}, {@code validation}.
 * Тест: {@code ./mvnw -pl rest-integrations test -Dtest=RestIntegrationTest}.
 */
@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(PaymentNotFoundException.class)
    ProblemDetail notFound(PaymentNotFoundException ex) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        detail.setType(URI.create("https://novera.local/errors/not-found"));
        detail.setTitle("Payment not found");
        return detail;
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    ProblemDetail conflict(IdempotencyConflictException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "idempotency key was reused with a different body");
        detail.setType(URI.create("https://novera.local/errors/idempotency-conflict"));
        detail.setTitle("Idempotency conflict");
        return detail;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException ex) {
        ProblemDetail detail = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        detail.setTitle("Validation failed");
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error -> errors.put(error.getField(), error.getDefaultMessage()));
        detail.setProperty("errors", errors);
        return detail;
    }
}
