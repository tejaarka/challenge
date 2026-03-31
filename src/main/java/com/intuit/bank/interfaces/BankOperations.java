package com.intuit.bank.interfaces;

import com.intuit.bank.enums.AccountType;
import com.intuit.bank.models.Account;
import com.intuit.bank.models.Transaction;

import java.time.LocalDate;
import java.util.List;

/**
 * Contract for all Bank service operations.
 * Every method that mutates state records a Transaction — even failures.
 */
public interface BankOperations {

    /**
     * Opens a new account.
     *
     * @param customerName  owner's full name
     * @param accountType   CHECKING or SAVINGS
     * @param initialDeposit must be > 0; SAVINGS requires >= 100
     * @return the newly created Account
     * @throws IllegalArgumentException if deposit rules are violated
     */
    Account openAccount(String customerName, AccountType accountType, double initialDeposit);

    /**
     * Closes an account.
     * Only succeeds when the balance is exactly zero.
     *
     * @throws IllegalStateException if balance is not zero
     * @throws IllegalArgumentException if account not found
     */
    void closeAccount(String accountNumber);

    /**
     * Deposits a positive amount into the account.
     * Records a SUCCESS transaction; records FAILED if amount <= 0.
     */
    Transaction deposit(String accountNumber, double amount);

    /**
     * Withdraws an amount from the account, enforcing account-type rules.
     *
     * CHECKING rules:
     *   - Debit transactions 1-10 per month are free.
     *   - From transaction 11 onward a $2.50 fee is applied per transaction.
     *   - Total deducted = amount + fee (if applicable); must not exceed balance.
     *
     * SAVINGS rules:
     *   - Balance after withdrawal must be >= $100.
     *   - Max 5 withdrawals per month; 6th attempt is recorded as FAILED.
     *
     * @return the recorded Transaction (SUCCESS or FAILED)
     */
    Transaction withdraw(String accountNumber, double amount);

    /**
     * Transfers amount from one account to another.
     * Atomically debits fromAccount and credits toAccount.
     * Applies all CHECKING fee and SAVINGS rules to the debit side.
     * If debit fails, no credit is applied and both sides record FAILED.
     *
     * @return list of two transactions: [debit, credit] on success,
     *         or a single-element list with the failed debit on failure
     */
    List<Transaction> transfer(String fromAccountNumber, String toAccountNumber, double amount);

    /**
     * Returns transactions for an account filtered by date range (inclusive).
     */
    List<Transaction> getTransactionHistory(String accountNumber,
                                            LocalDate startDate,
                                            LocalDate endDate);

    /**
     * Applies 2% interest to all SAVINGS account balances and resets
     * monthly counters on all accounts (simulates month-end processing).
     */
    void applyMonthlyInterest();

    /**
     * Generates and prints a formatted monthly statement to stdout.
     * Includes all transactions and the ending balance.
     */
    void generateMonthlyStatement(String accountNumber);

    /**
     * Retrieves an account by its account number.
     *
     * @throws IllegalArgumentException if not found
     */
    Account getAccount(String accountNumber);
}
