package dev.novera.trainer.rest.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;

/*
 * Упражнение 01 «Idempotency-Key».
 * charge по одному Idempotency-Key возвращает тот же ответ, конфликтует при другом теле и схлопывает параллельные вызовы.
 * Меняйте класс PaymentService, метод charge:
 * сейчас там заглушка UnsupportedOperationException("exercise").
 * Тест: ./mvnw -pl rest-integrations test -Dtest=RestIntegrationTest
 */

@Entity
@Table(name = "payment_row")
class PaymentRow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private long amount;
    private String currency;
    private String recipient;

    public PaymentRow() {
    }

    public PaymentRow(long amount, String currency, String recipient) {
        this.amount = amount;
        this.currency = currency;
        this.recipient = recipient;
    }

    public Long getId() {
        return id;
    }

    public long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }
}

@Entity
@Table(name = "idempotency_row")
class IdempotencyRow {
    @Id
    private String key;
    @Column(nullable = false)
    private String requestHash;
    private Long paymentId;
    private long amount;
    private String currency;

    public IdempotencyRow() {
    }

    public IdempotencyRow(String key, String requestHash) {
        this.key = key;
        this.requestHash = requestHash;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public void setPayment(PaymentRow payment) {
        this.paymentId = payment.getId();
        this.amount = payment.getAmount();
        this.currency = payment.getCurrency();
    }

    public long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }
}

interface PaymentRowRepository extends JpaRepository<PaymentRow, Long> {
}

interface IdempotencyRepository extends JpaRepository<IdempotencyRow, String> {
}

record PaymentRequest(@Positive long amount, @NotBlank String currency, @NotBlank String recipient) {
}

record PaymentReceipt(long id, long amount, String currency, boolean replay) {
}



@RestController
class PaymentController {
    private final PaymentService service;

    PaymentController(PaymentService service) {
        this.service = service;
    }

    @PostMapping("/api/payments")
    ResponseEntity<PaymentReceipt> create(@RequestHeader("Idempotency-Key") String key, @RequestBody @jakarta.validation.Valid PaymentRequest request) {
        PaymentReceipt receipt = service.charge(key, request);
        return ResponseEntity.status(receipt.replay() ? 200 : 201).body(receipt);
    }

    @org.springframework.web.bind.annotation.GetMapping("/api/payments/{id}")
    PaymentReceipt get(@org.springframework.web.bind.annotation.PathVariable long id) {
        return service.get(id);
    }
}

/**
 * Упражнение 01 «Idempotency-Key».
 * charge по одному Idempotency-Key возвращает тот же ответ, конфликтует при другом теле и схлопывает параллельные вызовы.
 * Реализуйте {@code charge}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl rest-integrations test -Dtest=RestIntegrationTest}.
 */
@org.springframework.stereotype.Service
class PaymentService {
    private final PaymentTx tx;
    private final java.util.concurrent.ConcurrentHashMap<String, Object> locks = new java.util.concurrent.ConcurrentHashMap<>();

    PaymentService(PaymentTx tx) {
        this.tx = tx;
    }

    PaymentReceipt charge(String key, PaymentRequest request) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        synchronized (locks.computeIfAbsent(key, ignored -> new Object())) {
            try {
                return tx.reserveAndCharge(key, hash(request), request);
            } catch (DataIntegrityViolationException ex) {
                return tx.loadExisting(key, hash(request));
            }
        }
    }

    PaymentReceipt get(long id) {
        return tx.loadPayment(id);
    }

    static String hash(PaymentRequest request) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((request.amount() + "|" + request.currency() + "|" + request.recipient()).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}

@org.springframework.stereotype.Service
class PaymentTx {
    private final IdempotencyRepository idempotency;
    private final PaymentRowRepository payments;

    PaymentTx(IdempotencyRepository idempotency, PaymentRowRepository payments) {
        this.idempotency = idempotency;
        this.payments = payments;
    }

    @Transactional
    public PaymentReceipt reserveAndCharge(String key, String hash, PaymentRequest request) {
        Optional<IdempotencyRow> existing = idempotency.findById(key);
        if (existing.isPresent()) {
            return fromExisting(existing.get(), hash);
        }
        IdempotencyRow row = new IdempotencyRow(key, hash);
        idempotency.saveAndFlush(row);
        PaymentRow payment = payments.saveAndFlush(new PaymentRow(request.amount(), request.currency(), request.recipient()));
        row.setPayment(payment);
        idempotency.saveAndFlush(row);
        return new PaymentReceipt(payment.getId(), payment.getAmount(), payment.getCurrency(), false);
    }

    @Transactional(readOnly = true)
    public PaymentReceipt loadExisting(String key, String hash) {
        IdempotencyRow row = idempotency.findById(key).orElseThrow(() -> new IllegalStateException("missing " + key));
        return fromExisting(row, hash);
    }

    @Transactional(readOnly = true)
    public PaymentReceipt loadPayment(long id) {
        PaymentRow payment = payments.findById(id).orElseThrow(() -> new PaymentNotFoundException(id));
        return new PaymentReceipt(payment.getId(), payment.getAmount(), payment.getCurrency(), true);
    }

    private static PaymentReceipt fromExisting(IdempotencyRow row, String hash) {
        if (!row.getRequestHash().equals(hash)) {
            throw new IdempotencyConflictException(row.getRequestHash());
        }
        return new PaymentReceipt(row.getPaymentId(), row.getAmount(), row.getCurrency(), true);
    }
}
