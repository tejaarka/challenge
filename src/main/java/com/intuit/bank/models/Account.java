package com.intuit.bank.models;

import com.intuit.bank.enums.AccountType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Represents a bank account.
 *
 * State mutation (balance, counters) is package-private so only the Bank
 * service can modify it — callers receive a read-only view via getters.
 */
public class Account {

    // -- Identity --
    private final String accountNumber;
    private final String customerName;
    private final AccountType accountType;

    // -- Mutable state (managed by Bank) --
    private double balance;
    private final List<Transaction> transactionHistory;

    /**
     * Monthly transaction count resets each billing cycle.
     * Tracks all debits (withdrawals + transfer debits) for CHECKING fee logic.
     */
    private int monthlyTransactionCount;

    /**
     * Tracks WITHDRAWAL + TRANSFER_DEBIT for SAVINGS monthly cap (max 5).
     */
    private int monthlyWithdrawalCount;

    public Account(String customerName, AccountType accountType, double initialDeposit) {
        this.accountNumber           = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.customerName            = customerName;
        this.accountType             = accountType;
        this.balance                 = initialDeposit;
        this.transactionHistory      = new ArrayList<>();
        this.monthlyTransactionCount = 0;
        this.monthlyWithdrawalCount  = 0;
    }

    // --- Getters ---

    public String getAccountNumber() { return accountNumber; }

    public String getCustomerName() { return customerName; }

    public AccountType getAccountType() { return accountType; }

    public double getBalance() { return balance; }

    public int getMonthlyTransactionCount() { return monthlyTransactionCount; }

    public int getMonthlyWithdrawalCount() { return monthlyWithdrawalCount; }

    /** Returns an unmodifiable view of the transaction history. */
    public List<Transaction> getTransactionHistory() {
        return Collections.unmodifiableList(transactionHistory);
    }

    // --- Mutators: intended for Bank service layer use only ---

    public void setBalance(double balance) {
        this.balance = balance;
    }

    public void addTransaction(Transaction transaction) {
        transactionHistory.add(transaction);
    }

    public void incrementMonthlyTransactionCount() {
        monthlyTransactionCount++;
    }

    public void incrementMonthlyWithdrawalCount() {
        monthlyWithdrawalCount++;
    }

    /** Called by Bank.applyMonthlyInterest() at the start of each new billing cycle. */
    public void resetMonthlyCounters() {
        monthlyTransactionCount = 0;
        monthlyWithdrawalCount  = 0;
    }

    @Override
    public String toString() {
        return String.format("Account[%s | %s | %s | Balance=$%.2f]",
                accountNumber, customerName, accountType, balance);
    }
}
