package dev.novera.trainer.jpa.service;

import dev.novera.trainer.jpa.model.LedgerAccount;
import dev.novera.trainer.jpa.repo.LedgerAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {
    private final LedgerAccountRepository accounts;

    public TransferService(LedgerAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional(rollbackFor = Exception.class)
    public void withdraw(long accountId, long amount) throws InsufficientFundsException {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        LedgerAccount account = accounts.findById(accountId).orElseThrow();
        account.setBalance(account.getBalance() - amount);
        if (account.getBalance() < 0) {
            throw new InsufficientFundsException(accountId);
        }
    }
}
