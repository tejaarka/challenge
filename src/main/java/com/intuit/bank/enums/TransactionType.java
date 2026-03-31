package com.intuit.bank.enums;

public enum TransactionType {
    DEPOSIT,
    WITHDRAWAL,
    TRANSFER_DEBIT,   // outgoing side of a transfer
    TRANSFER_CREDIT,  // incoming side of a transfer
    INTEREST          // monthly interest credit for SAVINGS
}
