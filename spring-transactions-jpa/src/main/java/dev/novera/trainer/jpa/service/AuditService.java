package dev.novera.trainer.jpa.service;

import dev.novera.trainer.jpa.model.AuditEvent;
import dev.novera.trainer.jpa.repo.AuditEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Упражнение 03 «REQUIRES_NEW».
 * record пишет аудит в отдельной транзакции REQUIRES_NEW, чтобы он пережил откат платежа.
 * Реализуйте {@code record}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest}.
 */
@Service
public class AuditService {
    private final AuditEventRepository audits;

    public AuditService(AuditEventRepository audits) {
        this.audits = audits;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String ref) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        audits.save(new AuditEvent(ref));
    }
}
