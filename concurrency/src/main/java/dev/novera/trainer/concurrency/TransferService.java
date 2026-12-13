package dev.novera.trainer.concurrency;

/** Locks accounts in id order so opposite transfers cannot deadlock. */
public final class TransferService {
    public void transfer(Account from, Account to, int amount) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (from.id() == to.id()) {
            throw new IllegalArgumentException("same account");
        }
        Account first = from.id() < to.id() ? from : to;
        Account second = first == from ? to : from;
        synchronized (first) {
            synchronized (second) {
                if (from.balance() < amount) {
                    throw new IllegalStateException("funds");
                }
                from.withdraw(amount);
                to.deposit(amount);
            }
        }
    }

    public static final class Account {
        private final int id;
        private int balance;

        public Account(int id, int balance) {
            this.id = id;
            this.balance = balance;
        }

        public int id() {
            return id;
        }

        public int balance() {
            return balance;
        }

        void withdraw(int amount) {
            balance -= amount;
        }

        void deposit(int amount) {
            balance += amount;
        }
    }
}
