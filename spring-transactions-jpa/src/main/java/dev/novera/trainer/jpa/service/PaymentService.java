package dev.novera.trainer.jpa.service;

import dev.novera.trainer.jpa.model.Payment;
import dev.novera.trainer.jpa.repo.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Упражнение 03 «REQUIRES_NEW».
 * pay падает после записи аудита, и платёж откатывается.
 * Реализуйте {@code pay}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest}.
 */
@Service
public class PaymentService {
    private final PaymentRepository payments;
    private final AuditService audit;

    public PaymentService(PaymentRepository payments, AuditService audit) {
        this.payments = payments;
        this.audit = audit;
    }

    @Transactional
    public void pay(String ref, long amount) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        audit.record(ref);
        payments.save(new Payment(ref, amount));
        throw new IllegalStateException("gateway down");
    }
}
