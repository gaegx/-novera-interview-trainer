package dev.novera.trainer.jpa.service;

public class InsufficientFundsException extends Exception {
    public InsufficientFundsException(long accountId) {
        super("account " + accountId);
    }
}
