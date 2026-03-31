package com.intuit.bank.models;

import com.intuit.bank.enums.TransactionStatus;
import com.intuit.bank.enums.TransactionType;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Immutable record of a single bank transaction.
 * Created by Bank service methods; never mutated after construction.
 */
public class Transaction {

    private final String transactionId;
    private final LocalDateTime timestamp;
    private final TransactionType type;
    private final double amount;
    private final double balanceBefore;
    private final double balanceAfter;
    private final TransactionStatus status;
    private final String failReason;       // null when status == SUCCESS

    /** Constructor for a successful transaction. */
    public Transaction(TransactionType type,
                       double amount,
                       double balanceBefore,
                       double balanceAfter) {
        this.transactionId = UUID.randomUUID().toString();
        this.timestamp     = LocalDateTime.now();
        this.type          = type;
        this.amount        = amount;
        this.balanceBefore = balanceBefore;
        this.balanceAfter  = balanceAfter;
        this.status        = TransactionStatus.SUCCESS;
        this.failReason    = null;
    }

    /** Constructor for a failed transaction. Balance is unchanged on failure. */
    public Transaction(TransactionType type,
                       double amount,
                       double balanceBefore,
                       String failReason) {
        this.transactionId = UUID.randomUUID().toString();
        this.timestamp     = LocalDateTime.now();
        this.type          = type;
        this.amount        = amount;
        this.balanceBefore = balanceBefore;
        this.balanceAfter  = balanceBefore;  // no change on failure
        this.status        = TransactionStatus.FAILED;
        this.failReason    = failReason;
    }

    // --- Getters ---

    public String getTransactionId() { return transactionId; }

    public LocalDateTime getTimestamp() { return timestamp; }

    public TransactionType getType() { return type; }

    public double getAmount() { return amount; }

    public double getBalanceBefore() { return balanceBefore; }

    public double getBalanceAfter() { return balanceAfter; }

    public TransactionStatus getStatus() { return status; }

    public String getFailReason() { return failReason; }

    @Override
    public String toString() {
        String core = String.format("[%s] %-16s %s  $%8.2f  before=$%9.2f  after=$%9.2f",
                timestamp.toLocalDate(),
                type,
                status,
                amount,
                balanceBefore,
                balanceAfter);
        return status == TransactionStatus.FAILED
                ? core + "  REASON: " + failReason
                : core;
    }
}
