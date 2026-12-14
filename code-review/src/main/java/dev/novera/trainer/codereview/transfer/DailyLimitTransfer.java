package dev.novera.trainer.codereview.transfer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Суточный лимит на сумму успешных переводов с одного счёта.
 * <p>
 * Повтор с тем же Idempotency-Key возвращает прежний чек и не увеличивает ни баланс, ни лимит.
 * Два параллельных перевода не должны вместе превысить лимит: проверка суммы и списание — под одной
 * блокировкой строки счёта. {@code Gate.pass()} оставьте до захвата блокировок.
 * <p>
 * День считается по UTC. Сумма сверх лимита — {@link DailyLimitExceededException}.
 */
@Service
public class DailyLimitTransfer {
    private final AccountRepository accounts;
    private final DailyTransferRepository transfers;
    private final DailyKeyRepository keys;

    public DailyLimitTransfer(AccountRepository accounts, DailyTransferRepository transfers, DailyKeyRepository keys) {
        this.accounts = accounts;
        this.transfers = transfers;
        this.keys = keys;
    }

    @Transactional
    public TransferReceipt transfer(long fromId, long toId, BigDecimal amount, String idempotencyKey, BigDecimal dailyLimit) {
        throw new UnsupportedOperationException("exercise");
    }
}

class DailyLimitExceededException extends RuntimeException {
    DailyLimitExceededException() {
        super("daily limit");
    }
}

@Entity
@Table(name = "daily_transfer")
class DailyTransfer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private long fromId;
    private long toId;
    @Column(nullable = false, precision = 30, scale = 20)
    private BigDecimal amount;
    @Column(nullable = false)
    private LocalDate day;

    public DailyTransfer() {
    }

    DailyTransfer(long fromId, long toId, BigDecimal amount, LocalDate day) {
        this.fromId = fromId;
        this.toId = toId;
        this.amount = amount;
        this.day = day;
    }

    public Long getId() {
        return id;
    }
}

@Entity
@Table(name = "daily_key")
class DailyKey {
    @Id
    private String key;
    private Long transferId;
    @Column(precision = 30, scale = 20)
    private BigDecimal amount;

    public DailyKey() {
    }

    DailyKey(String key, Long transferId, BigDecimal amount) {
        this.key = key;
        this.transferId = transferId;
        this.amount = amount;
    }

    public Long getTransferId() {
        return transferId;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}

interface DailyTransferRepository extends JpaRepository<DailyTransfer, Long> {
    @Query("select coalesce(sum(t.amount), 0) from DailyTransfer t where t.fromId = :fromId and t.day = :day")
    BigDecimal spent(@Param("fromId") long fromId, @Param("day") LocalDate day);
}

interface DailyKeyRepository extends JpaRepository<DailyKey, String> {
}
