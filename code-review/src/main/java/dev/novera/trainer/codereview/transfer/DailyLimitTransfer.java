package dev.novera.trainer.codereview.transfer;

import dev.novera.trainer.codereview.support.Gate;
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
import java.time.ZoneOffset;
import java.util.Objects;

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
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(dailyLimit, "dailyLimit");
        if (idempotencyKey.isBlank() || fromId == toId || amount.signum() <= 0 || dailyLimit.signum() < 0) {
            throw new IllegalArgumentException("transfer");
        }
        var existing = keys.findById(idempotencyKey);
        if (existing.isPresent()) {
            DailyKey saved = existing.get();
            return new TransferReceipt(saved.getTransferId(), saved.getAmount(), "PAID", true);
        }
        Gate.pass();
        long firstId = Math.min(fromId, toId);
        long secondId = Math.max(fromId, toId);
        Account first = accounts.lockById(firstId).orElseThrow();
        Account second = accounts.lockById(secondId).orElseThrow();
        Account from = fromId == firstId ? first : second;
        Account to = toId == firstId ? first : second;
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        BigDecimal spent = transfers.spent(fromId, today);
        if (spent.add(amount).compareTo(dailyLimit) > 0) {
            throw new DailyLimitExceededException();
        }
        if (from.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException();
        }
        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));
        DailyTransfer row = transfers.save(new DailyTransfer(fromId, toId, amount, today));
        keys.save(new DailyKey(idempotencyKey, row.getId(), amount));
        return new TransferReceipt(row.getId(), amount, "PAID", false);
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
