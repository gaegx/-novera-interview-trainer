package dev.novera.trainer.codereview.transfer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.LockModeType;
import jakarta.persistence.Table;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

@Entity
@Table(name = "review_account")
class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String ownerName;
    @Column(nullable = false)
    private String cardNumber;
    @Column(nullable = false, precision = 30, scale = 20)
    private BigDecimal balance;

    public Account() {
    }

    public Account(String ownerName, String cardNumber, BigDecimal balance) {
        this.ownerName = ownerName;
        this.cardNumber = cardNumber;
        this.balance = balance;
    }

    public Long getId() {
        return id;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }
}

@Entity
@Table(name = "review_transfer")
class TransferRow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private long fromId;
    private long toId;
    @Column(nullable = false, precision = 30, scale = 20)
    private BigDecimal amount;
    @Column(nullable = false)
    private String status;

    public TransferRow() {
    }

    TransferRow(long fromId, long toId, BigDecimal amount, String status) {
        this.fromId = fromId;
        this.toId = toId;
        this.amount = amount;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public long getFromId() {
        return fromId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}

@Entity
@Table(name = "review_idempotency")
class IdempotencyRecord {
    @Id
    private String key;
    private Long transferId;
    @Column(precision = 30, scale = 20)
    private BigDecimal amount;

    public IdempotencyRecord() {
    }

    IdempotencyRecord(String key, Long transferId, BigDecimal amount) {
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

interface AccountRepository extends JpaRepository<Account, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> lockById(@Param("id") long id);
}

interface TransferRepository extends JpaRepository<TransferRow, Long> {
}

interface IdempotencyRepository extends JpaRepository<IdempotencyRecord, String> {
}

record TransferReceipt(Long id, BigDecimal amount, String status, boolean replay) {
}

record TransferRequest(long fromId, long toId, BigDecimal amount, String idempotencyKey) {
}

record TransferView(Long id, String ownerName, BigDecimal amount) {
}

class InsufficientFundsException extends RuntimeException {
    InsufficientFundsException() {
        super("insufficient funds");
    }
}

interface NotificationClient {
    void notifyPaid(long accountId, String cardNumber);
}

@org.springframework.stereotype.Component
class NoOpNotificationClient implements NotificationClient {
    @Override
    public void notifyPaid(long accountId, String cardNumber) {
    }
}
