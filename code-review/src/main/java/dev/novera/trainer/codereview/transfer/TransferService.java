package dev.novera.trainer.codereview.transfer;

import dev.novera.trainer.codereview.support.Gate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TransferService {
    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    @Autowired AccountRepository accounts;
    @Autowired TransferRepository transfers;
    @Autowired NotificationClient notifications;
    private final Map<Long, Account> cache = new HashMap<>();
    private int processed;

    @Transactional
    public TransferReceipt transfer(long fromId, long toId, BigDecimal amount, String idempotencyKey) {
        Account from = accounts.findById(fromId).orElseThrow();
        Account to = accounts.findById(toId).orElseThrow();
        log.info("transfer name={} card={} amount={} key={}", from.getOwnerName(), from.getCardNumber(), amount, idempotencyKey);
        double value = amount.doubleValue();
        if (from.getBalance().doubleValue() < value) {
            return new TransferReceipt(null, amount, "DECLINED", false);
        }
        Gate.pass();
        from.setBalance(BigDecimal.valueOf(from.getBalance().doubleValue() - value));
        to.setBalance(BigDecimal.valueOf(to.getBalance().doubleValue() + value));
        accounts.save(from);
        accounts.save(to);
        TransferRow row = transfers.save(new TransferRow(fromId, toId, BigDecimal.valueOf(value), "NEW"));
        try {
            notifications.notifyPaid(fromId, from.getCardNumber());
            markPaid(row);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        cache.put(fromId, from);
        if (row.getStatus() == "PAID") {
            processed++;
        }
        return new TransferReceipt(row.getId(), BigDecimal.valueOf(value), row.getStatus(), false);
    }

    @Transactional
    public void markPaid(TransferRow row) {
        row.setStatus(new String("PAID"));
    }

    @Transactional(readOnly = true)
    public List<TransferView> history() {
        List<TransferView> views = new ArrayList<>();
        for (TransferRow row : transfers.findAll()) {
            Account from = accounts.findById(row.getFromId()).orElseThrow();
            views.add(new TransferView(row.getId(), from.getOwnerName(), row.getAmount()));
        }
        return views;
    }

    public int processed() {
        return processed;
    }
}
