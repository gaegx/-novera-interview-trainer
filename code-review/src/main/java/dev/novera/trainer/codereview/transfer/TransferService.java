package dev.novera.trainer.codereview.transfer;

import dev.novera.trainer.codereview.support.Gate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TransferService {
    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    private final AccountRepository accounts;
    private final TransferRepository transfers;
    private final IdempotencyRepository idempotency;
    private final NotificationClient notifications;

    public TransferService(AccountRepository accounts, TransferRepository transfers,
                           IdempotencyRepository idempotency, NotificationClient notifications) {
        this.accounts = accounts;
        this.transfers = transfers;
        this.idempotency = idempotency;
        this.notifications = notifications;
    }

    @Transactional
    public TransferReceipt transfer(long fromId, long toId, BigDecimal amount, String idempotencyKey) {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        if (idempotencyKey.isBlank() || fromId == toId || amount.signum() <= 0) {
            throw new IllegalArgumentException("transfer");
        }
        var existing = idempotency.findById(idempotencyKey);
        if (existing.isPresent()) {
            IdempotencyRecord saved = existing.get();
            return new TransferReceipt(saved.getTransferId(), saved.getAmount(), "PAID", true);
        }
        log.info("transfer fromId={} toId={} key={}", fromId, toId, idempotencyKey);
        Gate.pass();
        long firstId = Math.min(fromId, toId);
        long secondId = Math.max(fromId, toId);
        Account first = accounts.lockById(firstId).orElseThrow();
        Account second = accounts.lockById(secondId).orElseThrow();
        Account from = fromId == firstId ? first : second;
        Account to = toId == firstId ? first : second;
        if (from.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException();
        }
        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));
        TransferRow row = transfers.save(new TransferRow(fromId, toId, amount, "PAID"));
        idempotency.save(new IdempotencyRecord(idempotencyKey, row.getId(), amount));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    notifications.notifyPaid(fromId, null);
                } catch (RuntimeException ex) {
                    log.warn("notification failed for account {}", fromId);
                }
            }
        });
        return new TransferReceipt(row.getId(), amount, "PAID", false);
    }

    @Transactional(readOnly = true)
    public List<TransferView> history() {
        List<TransferRow> rows = transfers.findAll();
        List<Long> ids = rows.stream().map(TransferRow::getFromId).distinct().toList();
        Map<Long, Account> byId = accounts.findAllById(ids).stream()
                .collect(Collectors.toMap(Account::getId, Function.identity()));
        List<TransferView> views = new ArrayList<>();
        for (TransferRow row : rows) {
            views.add(new TransferView(row.getId(), byId.get(row.getFromId()).getOwnerName(), row.getAmount()));
        }
        return views;
    }
}
