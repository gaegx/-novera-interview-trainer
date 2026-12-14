package dev.novera.trainer.ms.contract;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Упражнение 04 «Pact-стиль».
 * get отвечает по /orders/{id} так, как ждёт потребитель контракта.
 * Реализуйте {@code get}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest}.
 */
@SpringBootApplication
public class ContractApplication {
    public static void main(String[] args) {
        org.springframework.boot.SpringApplication.run(ContractApplication.class, args);
    }

    /**
     * Упражнение 04 «Pact-стиль».
     * get отвечает по /orders/{id} так, как ждёт потребитель контракта.
     * Реализуйте {@code get}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
     * Тест: {@code ./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest}.
     */
    @RestController
    static class OrderQueryController {
        @GetMapping("/orders/{id}")
        Map<String, Object> get(@PathVariable long id) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
            return Map.of("id", id, "status", "NEW", "total", "19.90");
        }
    }
}
