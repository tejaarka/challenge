package com.intuit.bank.service;

import com.intuit.bank.enums.AccountType;
import com.intuit.bank.enums.TransactionStatus;
import com.intuit.bank.enums.TransactionType;
import com.intuit.bank.interfaces.BankOperations;
import com.intuit.bank.models.Account;
import com.intuit.bank.models.Transaction;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Core banking service that enforces all account rules and records every
 * transaction attempt (success or failure) into the account's history.
 *
 * CHECKING rules:
 *   - No minimum balance.
 *   - First 10 debit transactions (withdrawals + transfer debits) per month are free.
 *   - From the 11th debit onward, a $2.50 fee is charged per transaction.
 *
 * SAVINGS rules:
 *   - Minimum balance of $100 must be maintained after any withdrawal.
 *   - Earns 2% monthly interest (applied via applyMonthlyInterest()).
 *   - Maximum 5 withdrawals (including transfer debits) per month.
 */
public class Bank implements BankOperations {

    private static final double CHECKING_FEE          = 2.50;
    private static final int    CHECKING_FREE_TXNS     = 10;
    private static final double SAVINGS_MIN_BALANCE    = 100.00;
    private static final int    SAVINGS_MAX_WITHDRAWALS = 5;
    private static final double SAVINGS_INTEREST_RATE  = 0.02;

    /** accountNumber -> Account */
    private final Map<String, Account> accounts = new LinkedHashMap<>();

    // -------------------------------------------------------------------------
    // Account lifecycle
    // -------------------------------------------------------------------------

    @Override
    public Account openAccount(String customerName, AccountType accountType, double initialDeposit) {
        if (initialDeposit <= 0) {
            throw new IllegalArgumentException("Initial deposit must be greater than zero.");
        }
        if (accountType == AccountType.SAVINGS && initialDeposit < SAVINGS_MIN_BALANCE) {
            throw new IllegalArgumentException(
                    String.format("SAVINGS accounts require a minimum initial deposit of $%.2f.", SAVINGS_MIN_BALANCE));
        }

        Account account = new Account(customerName, accountType, initialDeposit);

        // Record the opening deposit as the first transaction
        Transaction opening = new Transaction(
                TransactionType.DEPOSIT, initialDeposit, 0.0, initialDeposit);
        account.addTransaction(opening);

        accounts.put(account.getAccountNumber(), account);
        System.out.printf("Opened %s account for %s — Account#: %s  Balance: $%.2f%n",
                accountType, customerName, account.getAccountNumber(), account.getBalance());
        return account;
    }

    @Override
    public void closeAccount(String accountNumber) {
        Account account = getAccount(accountNumber);
        if (account.getBalance() != 0.0) {
            throw new IllegalStateException(
                    String.format("Cannot close account %s: balance must be $0.00 (current: $%.2f).",
                            accountNumber, account.getBalance()));
        }
        accounts.remove(accountNumber);
        System.out.printf("Closed account %s for %s.%n", accountNumber, account.getCustomerName());
    }

    // -------------------------------------------------------------------------
    // Deposit
    // -------------------------------------------------------------------------

    @Override
    public Transaction deposit(String accountNumber, double amount) {
        Account account = getAccount(accountNumber);

        if (amount <= 0) {
            Transaction failed = new Transaction(
                    TransactionType.DEPOSIT, amount, account.getBalance(),
                    "Deposit amount must be positive.");
            account.addTransaction(failed);
            printTransaction(account, failed);
            return failed;
        }

        double before = account.getBalance();
        double after  = before + amount;
        account.setBalance(after);

        Transaction txn = new Transaction(TransactionType.DEPOSIT, amount, before, after);
        account.addTransaction(txn);
        printTransaction(account, txn);
        return txn;
    }

    // -------------------------------------------------------------------------
    // Withdrawal
    // -------------------------------------------------------------------------

    @Override
    public Transaction withdraw(String accountNumber, double amount) {
        Account account = getAccount(accountNumber);
        return executeWithdrawal(account, amount, TransactionType.WITHDRAWAL);
    }

    /**
     * Shared withdrawal logic used by both withdraw() and the debit side of transfer().
     * Enforces CHECKING fee logic and SAVINGS rules, then records the transaction.
     */
    private Transaction executeWithdrawal(Account account, double amount, TransactionType type) {
        double before = account.getBalance();

        if (amount <= 0) {
            Transaction failed = new Transaction(type, amount, before, "Withdrawal amount must be positive.");
            account.addTransaction(failed);
            printTransaction(account, failed);
            return failed;
        }

        // SAVINGS: max withdrawals per month
        if (account.getAccountType() == AccountType.SAVINGS) {
            if (account.getMonthlyWithdrawalCount() >= SAVINGS_MAX_WITHDRAWALS) {
                Transaction failed = new Transaction(type, amount, before,
                        "SAVINGS monthly withdrawal limit of " + SAVINGS_MAX_WITHDRAWALS + " reached.");
                account.addTransaction(failed);
                printTransaction(account, failed);
                return failed;
            }
        }

        // CHECKING: fee applies from the 11th debit onward
        double fee = 0.0;
        if (account.getAccountType() == AccountType.CHECKING
                && account.getMonthlyTransactionCount() >= CHECKING_FREE_TXNS) {
            fee = CHECKING_FEE;
        }

        double totalDeduct = amount + fee;

        // Insufficient funds check
        if (before - totalDeduct < 0) {
            String reason = fee > 0
                    ? String.format("Insufficient funds. Need $%.2f ($%.2f + $%.2f fee), have $%.2f.",
                        totalDeduct, amount, fee, before)
                    : String.format("Insufficient funds. Need $%.2f, have $%.2f.", amount, before);
            Transaction failed = new Transaction(type, amount, before, reason);
            account.addTransaction(failed);
            printTransaction(account, failed);
            return failed;
        }

        // SAVINGS: minimum balance check
        if (account.getAccountType() == AccountType.SAVINGS) {
            if (before - totalDeduct < SAVINGS_MIN_BALANCE) {
                Transaction failed = new Transaction(type, amount, before,
                        String.format("SAVINGS minimum balance of $%.2f would be violated (would leave $%.2f).",
                                SAVINGS_MIN_BALANCE, before - totalDeduct));
                account.addTransaction(failed);
                printTransaction(account, failed);
                return failed;
            }
        }

        // All checks passed — execute
        double after = before - totalDeduct;
        account.setBalance(after);
        account.incrementMonthlyTransactionCount();

        // Only SAVINGS tracks withdrawalCount (max-5 monthly cap).
        // CHECKING only tracks monthlyTransactionCount (for the fee threshold).
        if (account.getAccountType() == AccountType.SAVINGS) {
            account.incrementMonthlyWithdrawalCount();
        }

        // Record the full deducted amount so balance math is always consistent.
        // If a fee was applied, record it as a separate INTEREST-type debit for clarity.
        Transaction txn = new Transaction(type, amount, before, before - amount);
        account.addTransaction(txn);

        if (fee > 0) {
            double feeBalanceBefore = before - amount;
            Transaction feeTxn = new Transaction(
                    TransactionType.WITHDRAWAL, fee, feeBalanceBefore, after);
            account.addTransaction(feeTxn);
            System.out.printf("  [%s] Monthly transaction fee applied: -$%.2f%n",
                    account.getAccountNumber(), fee);
        }

        printTransaction(account, txn);
        return txn;
    }

    // -------------------------------------------------------------------------
    // Transfer
    // -------------------------------------------------------------------------

    @Override
    public List<Transaction> transfer(String fromAccountNumber, String toAccountNumber, double amount) {
        Account from = getAccount(fromAccountNumber);
        Account to   = getAccount(toAccountNumber);

        System.out.printf("Transfer $%.2f from %s to %s%n",
                amount, fromAccountNumber, toAccountNumber);

        // Attempt debit — uses the same rule-enforcement as withdrawal
        Transaction debit = executeWithdrawal(from, amount, TransactionType.TRANSFER_DEBIT);

        if (debit.getStatus() == TransactionStatus.FAILED) {
            // Record a mirrored FAILED credit so history is symmetric
            Transaction failedCredit = new Transaction(
                    TransactionType.TRANSFER_CREDIT, amount, to.getBalance(),
                    "Transfer debit failed: " + debit.getFailReason());
            to.addTransaction(failedCredit);
            return Collections.singletonList(debit);
        }

        // Debit succeeded — apply credit
        double creditBefore = to.getBalance();
        double creditAfter  = creditBefore + amount;
        to.setBalance(creditAfter);
        Transaction credit = new Transaction(
                TransactionType.TRANSFER_CREDIT, amount, creditBefore, creditAfter);
        to.addTransaction(credit);
        printTransaction(to, credit);

        List<Transaction> result = new ArrayList<>();
        result.add(debit);
        result.add(credit);
        return result;
    }

    // -------------------------------------------------------------------------
    // History
    // -------------------------------------------------------------------------

    @Override
    public List<Transaction> getTransactionHistory(String accountNumber,
                                                    LocalDate startDate,
                                                    LocalDate endDate) {
        Account account = getAccount(accountNumber);
        return account.getTransactionHistory().stream()
                .filter(t -> {
                    LocalDate txnDate = t.getTimestamp().toLocalDate();
                    return !txnDate.isBefore(startDate) && !txnDate.isAfter(endDate);
                })
                .collect(Collectors.toList());
    }

    // -------------------------------------------------------------------------
    // Monthly processing
    // -------------------------------------------------------------------------

    @Override
    public void applyMonthlyInterest() {
        System.out.println("\n=== MONTH-END PROCESSING ===");
        for (Account account : accounts.values()) {
            if (account.getAccountType() == AccountType.SAVINGS) {
                double before   = account.getBalance();
                double interest = before * SAVINGS_INTEREST_RATE;
                double after    = before + interest;
                account.setBalance(after);

                Transaction txn = new Transaction(
                        TransactionType.INTEREST, interest, before, after);
                account.addTransaction(txn);
                System.out.printf("  Interest applied to %s (%s): +$%.2f  New balance: $%.2f%n",
                        account.getAccountNumber(), account.getCustomerName(), interest, after);
            }
            account.resetMonthlyCounters();
        }
        System.out.println("  Monthly counters reset for all accounts.");
        System.out.println("============================\n");
    }

    // -------------------------------------------------------------------------
    // Statement
    // -------------------------------------------------------------------------

    @Override
    public void generateMonthlyStatement(String accountNumber) {
        Account account = getAccount(accountNumber);
        System.out.println("\n" + "=".repeat(72));
        System.out.printf("  MONTHLY STATEMENT%n");
        System.out.printf("  Account : %s%n", account.getAccountNumber());
        System.out.printf("  Name    : %s%n", account.getCustomerName());
        System.out.printf("  Type    : %s%n", account.getAccountType());
        System.out.println("=".repeat(72));
        System.out.printf("  %-12s %-20s %-8s %10s %12s %12s%n",
                "Date", "Type", "Status", "Amount", "Before", "After");
        System.out.println("-".repeat(72));

        long successCount = 0;
        long failedCount  = 0;
        double totalDeposited  = 0;
        double totalWithdrawn  = 0;

        for (Transaction t : account.getTransactionHistory()) {
            System.out.printf("  %-12s %-20s %-8s %10.2f %12.2f %12.2f%s%n",
                    t.getTimestamp().toLocalDate(),
                    t.getType(),
                    t.getStatus(),
                    t.getAmount(),
                    t.getBalanceBefore(),
                    t.getBalanceAfter(),
                    t.getStatus() == TransactionStatus.FAILED ? "  [" + t.getFailReason() + "]" : "");

            if (t.getStatus() == TransactionStatus.SUCCESS) {
                successCount++;
                if (t.getType() == TransactionType.DEPOSIT
                        || t.getType() == TransactionType.TRANSFER_CREDIT
                        || t.getType() == TransactionType.INTEREST) {
                    totalDeposited += t.getAmount();
                } else {
                    totalWithdrawn += t.getAmount();
                }
            } else {
                failedCount++;
            }
        }

        System.out.println("-".repeat(72));
        System.out.printf("  Successful transactions : %d%n", successCount);
        System.out.printf("  Failed transactions     : %d%n", failedCount);
        System.out.printf("  Total credited          : $%.2f%n", totalDeposited);
        System.out.printf("  Total debited           : $%.2f%n", totalWithdrawn);
        System.out.printf("  Ending Balance          : $%.2f%n", account.getBalance());
        System.out.println("=".repeat(72) + "\n");
    }

    // -------------------------------------------------------------------------
    // Lookup
    // -------------------------------------------------------------------------

    @Override
    public Account getAccount(String accountNumber) {
        Account account = accounts.get(accountNumber);
        if (account == null) {
            throw new IllegalArgumentException("Account not found: " + accountNumber);
        }
        return account;
    }

    public Map<String, Account> getAllAccounts() {
        return Collections.unmodifiableMap(accounts);
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private void printTransaction(Account account, Transaction txn) {
        System.out.printf("  [%s] %s | %s $%.2f | Balance: $%.2f%s%n",
                account.getAccountNumber(),
                txn.getStatus(),
                txn.getType(),
                txn.getAmount(),
                txn.getBalanceAfter(),
                txn.getStatus() == TransactionStatus.FAILED ? " — " + txn.getFailReason() : "");
    }
}
