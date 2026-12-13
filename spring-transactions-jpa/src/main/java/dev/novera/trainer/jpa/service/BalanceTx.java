package dev.novera.trainer.jpa.service;

import dev.novera.trainer.jpa.model.BankAccount;
import dev.novera.trainer.jpa.repo.BankAccountRepository;
import dev.novera.trainer.jpa.support.Interleave;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BalanceTx {
    private final BankAccountRepository accounts;

    public BalanceTx(BankAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional
    public void apply(long id, long amount) {
        BankAccount account = accounts.findById(id).orElseThrow();
        Interleave.pass();
        account.setBalance(account.getBalance() + amount);
        accounts.saveAndFlush(account);
    }
}
