package com.intuit.bank;

import com.intuit.bank.enums.AccountType;
import com.intuit.bank.enums.TransactionStatus;
import com.intuit.bank.enums.TransactionType;
import com.intuit.bank.models.Account;
import com.intuit.bank.models.Transaction;
import com.intuit.bank.service.Bank;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Bank Account System Tests")
class BankTest {

    private Bank bank;

    @BeforeEach
    void setUp() {
        bank = new Bank();
    }

    // =========================================================================
    // openAccount
    // =========================================================================

    @Test
    @DisplayName("Open CHECKING account succeeds with valid deposit")
    void openCheckingAccount_validDeposit_succeeds() {
        Account account = bank.openAccount("Alice", AccountType.CHECKING, 500.00);
        assertNotNull(account);
        assertEquals(500.00, account.getBalance(), 0.001);
        assertEquals(AccountType.CHECKING, account.getAccountType());
        assertEquals("Alice", account.getCustomerName());
    }

    @Test
    @DisplayName("Open SAVINGS account succeeds with deposit >= $100")
    void openSavingsAccount_validDeposit_succeeds() {
        Account account = bank.openAccount("Bob", AccountType.SAVINGS, 100.00);
        assertNotNull(account);
        assertEquals(100.00, account.getBalance(), 0.001);
    }

    @Test
    @DisplayName("Open SAVINGS account fails if initial deposit < $100")
    void openSavingsAccount_belowMinimum_throwsException() {
        assertThrows(IllegalArgumentException.class,
                () -> bank.openAccount("Carol", AccountType.SAVINGS, 50.00));
    }

    @Test
    @DisplayName("Open account fails if initial deposit is zero")
    void openAccount_zeroDeposit_throwsException() {
        assertThrows(IllegalArgumentException.class,
                () -> bank.openAccount("Dave", AccountType.CHECKING, 0.00));
    }

    @Test
    @DisplayName("Open account fails if initial deposit is negative")
    void openAccount_negativeDeposit_throwsException() {
        assertThrows(IllegalArgumentException.class,
                () -> bank.openAccount("Eve", AccountType.CHECKING, -100.00));
    }

    @Test
    @DisplayName("Opening deposit is recorded as first SUCCESS transaction")
    void openAccount_recordsOpeningTransaction() {
        Account account = bank.openAccount("Frank", AccountType.CHECKING, 300.00);
        assertEquals(1, account.getTransactionHistory().size());
        Transaction t = account.getTransactionHistory().get(0);
        assertEquals(TransactionType.DEPOSIT, t.getType());
        assertEquals(TransactionStatus.SUCCESS, t.getStatus());
        assertEquals(300.00, t.getAmount(), 0.001);
        assertEquals(0.00, t.getBalanceBefore(), 0.001);
        assertEquals(300.00, t.getBalanceAfter(), 0.001);
    }

    // =========================================================================
    // closeAccount
    // =========================================================================

    @Test
    @DisplayName("Close account succeeds when balance is zero")
    void closeAccount_zeroBalance_succeeds() {
        Account account = bank.openAccount("Grace", AccountType.CHECKING, 100.00);
        String num = account.getAccountNumber();
        bank.withdraw(num, 100.00);
        assertDoesNotThrow(() -> bank.closeAccount(num));
        assertThrows(IllegalArgumentException.class, () -> bank.getAccount(num));
    }

    @Test
    @DisplayName("Close account fails when balance is not zero")
    void closeAccount_nonZeroBalance_throwsException() {
        Account account = bank.openAccount("Hank", AccountType.CHECKING, 200.00);
        assertThrows(IllegalStateException.class,
                () -> bank.closeAccount(account.getAccountNumber()));
    }

    @Test
    @DisplayName("getAccount throws for unknown account number")
    void getAccount_unknownNumber_throwsException() {
        assertThrows(IllegalArgumentException.class,
                () -> bank.getAccount("XXXXXXXX"));
    }

    // =========================================================================
    // deposit
    // =========================================================================

    @Test
    @DisplayName("Deposit positive amount increases balance and records SUCCESS")
    void deposit_positiveAmount_succeeds() {
        Account account = bank.openAccount("Iris", AccountType.CHECKING, 200.00);
        Transaction txn = bank.deposit(account.getAccountNumber(), 50.00);
        assertEquals(TransactionStatus.SUCCESS, txn.getStatus());
        assertEquals(250.00, account.getBalance(), 0.001);
        assertEquals(200.00, txn.getBalanceBefore(), 0.001);
        assertEquals(250.00, txn.getBalanceAfter(), 0.001);
    }

    @Test
    @DisplayName("Deposit of zero records FAILED transaction and leaves balance unchanged")
    void deposit_zeroAmount_recordsFailure() {
        Account account = bank.openAccount("Jack", AccountType.CHECKING, 200.00);
        Transaction txn = bank.deposit(account.getAccountNumber(), 0.00);
        assertEquals(TransactionStatus.FAILED, txn.getStatus());
        assertEquals(200.00, account.getBalance(), 0.001);
    }

    @Test
    @DisplayName("Deposit of negative amount records FAILED transaction")
    void deposit_negativeAmount_recordsFailure() {
        Account account = bank.openAccount("Karen", AccountType.CHECKING, 200.00);
        Transaction txn = bank.deposit(account.getAccountNumber(), -50.00);
        assertEquals(TransactionStatus.FAILED, txn.getStatus());
        assertEquals(200.00, account.getBalance(), 0.001);
    }

    // =========================================================================
    // withdraw — CHECKING
    // =========================================================================

    @Test
    @DisplayName("CHECKING withdrawal succeeds within balance")
    void withdraw_checking_basicSuccess() {
        Account account = bank.openAccount("Leo", AccountType.CHECKING, 300.00);
        Transaction txn = bank.withdraw(account.getAccountNumber(), 100.00);
        assertEquals(TransactionStatus.SUCCESS, txn.getStatus());
        assertEquals(200.00, account.getBalance(), 0.001);
    }

    @Test
    @DisplayName("CHECKING withdrawal fails when amount exceeds balance")
    void withdraw_checking_insufficientFunds_recordsFailure() {
        Account account = bank.openAccount("Mia", AccountType.CHECKING, 100.00);
        Transaction txn = bank.withdraw(account.getAccountNumber(), 200.00);
        assertEquals(TransactionStatus.FAILED, txn.getStatus());
        assertEquals(100.00, account.getBalance(), 0.001);
        assertNotNull(txn.getFailReason());
    }

    @Test
    @DisplayName("CHECKING: first 10 debit transactions are free, 11th incurs $2.50 fee")
    void withdraw_checking_feeAppliedAfter10Debits() {
        Account account = bank.openAccount("Nina", AccountType.CHECKING, 1000.00);
        String num = account.getAccountNumber();

        // 10 free withdrawals of $10 each
        for (int i = 0; i < 10; i++) {
            bank.withdraw(num, 10.00);
        }
        assertEquals(900.00, account.getBalance(), 0.001);
        assertEquals(10, account.getMonthlyTransactionCount());

        // 11th withdrawal: $20 + $2.50 fee = $22.50 deducted
        bank.withdraw(num, 20.00);
        assertEquals(877.50, account.getBalance(), 0.001);
    }

    @Test
    @DisplayName("CHECKING: 11th debit fails if fee would cause negative balance")
    void withdraw_checking_feeExceedsBalance_recordsFailure() {
        Account account = bank.openAccount("Oscar", AccountType.CHECKING, 1000.00);
        String num = account.getAccountNumber();

        for (int i = 0; i < 10; i++) {
            bank.withdraw(num, 90.00); // 10 × $90 = $900 debited, leaves $100
        }
        // Balance is $100. Attempt $99 — would need $99 + $2.50 = $101.50 > $100
        Transaction txn = bank.withdraw(num, 99.00);
        assertEquals(TransactionStatus.FAILED, txn.getStatus());
        assertEquals(100.00, account.getBalance(), 0.001);
    }

    // =========================================================================
    // withdraw — SAVINGS
    // =========================================================================

    @Test
    @DisplayName("SAVINGS withdrawal succeeds when balance stays >= $100")
    void withdraw_savings_aboveMinimum_succeeds() {
        Account account = bank.openAccount("Pam", AccountType.SAVINGS, 300.00);
        Transaction txn = bank.withdraw(account.getAccountNumber(), 100.00);
        assertEquals(TransactionStatus.SUCCESS, txn.getStatus());
        assertEquals(200.00, account.getBalance(), 0.001);
    }

    @Test
    @DisplayName("SAVINGS withdrawal fails when balance would drop below $100")
    void withdraw_savings_belowMinimum_recordsFailure() {
        Account account = bank.openAccount("Quinn", AccountType.SAVINGS, 150.00);
        Transaction txn = bank.withdraw(account.getAccountNumber(), 100.00);
        assertEquals(TransactionStatus.FAILED, txn.getStatus());
        assertEquals(150.00, account.getBalance(), 0.001);
        assertTrue(txn.getFailReason().contains("minimum balance"));
    }

    @Test
    @DisplayName("SAVINGS allows exactly 5 withdrawals per month")
    void withdraw_savings_fiveWithdrawals_allSucceed() {
        Account account = bank.openAccount("Ray", AccountType.SAVINGS, 1000.00);
        String num = account.getAccountNumber();
        for (int i = 0; i < 5; i++) {
            Transaction txn = bank.withdraw(num, 50.00);
            assertEquals(TransactionStatus.SUCCESS, txn.getStatus());
        }
        assertEquals(5, account.getMonthlyWithdrawalCount());
    }

    @Test
    @DisplayName("SAVINGS 6th withdrawal is rejected and records FAILED")
    void withdraw_savings_sixthWithdrawal_recordsFailure() {
        Account account = bank.openAccount("Sara", AccountType.SAVINGS, 1000.00);
        String num = account.getAccountNumber();
        for (int i = 0; i < 5; i++) {
            bank.withdraw(num, 50.00);
        }
        Transaction txn = bank.withdraw(num, 50.00);
        assertEquals(TransactionStatus.FAILED, txn.getStatus());
        assertTrue(txn.getFailReason().contains("withdrawal limit"));
    }

    @Test
    @DisplayName("SAVINGS withdrawal count resets after applyMonthlyInterest()")
    void withdraw_savings_countResetsAfterMonthEnd() {
        Account account = bank.openAccount("Tom", AccountType.SAVINGS, 1000.00);
        String num = account.getAccountNumber();
        for (int i = 0; i < 5; i++) {
            bank.withdraw(num, 50.00);
        }
        bank.applyMonthlyInterest(); // resets counters
        Transaction txn = bank.withdraw(num, 50.00); // should succeed in new month
        assertEquals(TransactionStatus.SUCCESS, txn.getStatus());
    }

    // =========================================================================
    // transfer
    // =========================================================================

    @Test
    @DisplayName("Transfer succeeds: debit and credit both recorded as SUCCESS")
    void transfer_valid_botSidesRecordSuccess() {
        Account from = bank.openAccount("Uma", AccountType.CHECKING, 500.00);
        Account to   = bank.openAccount("Vic", AccountType.CHECKING, 200.00);
        List<Transaction> result = bank.transfer(
                from.getAccountNumber(), to.getAccountNumber(), 150.00);
        assertEquals(2, result.size());
        assertEquals(TransactionStatus.SUCCESS, result.get(0).getStatus());
        assertEquals(TransactionStatus.SUCCESS, result.get(1).getStatus());
        assertEquals(350.00, from.getBalance(), 0.001);
        assertEquals(350.00, to.getBalance(), 0.001);
    }

    @Test
    @DisplayName("Transfer fails when source has insufficient funds; no credit applied")
    void transfer_insufficientFunds_noCreditApplied() {
        Account from = bank.openAccount("Wes", AccountType.CHECKING, 100.00);
        Account to   = bank.openAccount("Xia", AccountType.CHECKING, 200.00);
        List<Transaction> result = bank.transfer(
                from.getAccountNumber(), to.getAccountNumber(), 500.00);
        assertEquals(1, result.size());
        assertEquals(TransactionStatus.FAILED, result.get(0).getStatus());
        assertEquals(100.00, from.getBalance(), 0.001); // unchanged
        assertEquals(200.00, to.getBalance(),   0.001); // unchanged
    }

    @Test
    @DisplayName("Transfer debit on SAVINGS counts toward monthly withdrawal limit")
    void transfer_savings_countsAsWithdrawal() {
        Account from = bank.openAccount("Yara", AccountType.SAVINGS, 1000.00);
        Account to   = bank.openAccount("Zach", AccountType.CHECKING, 200.00);
        for (int i = 0; i < 5; i++) {
            bank.transfer(from.getAccountNumber(), to.getAccountNumber(), 10.00);
        }
        assertEquals(5, from.getMonthlyWithdrawalCount());
        // 6th transfer debit should fail
        List<Transaction> result = bank.transfer(
                from.getAccountNumber(), to.getAccountNumber(), 10.00);
        assertEquals(TransactionStatus.FAILED, result.get(0).getStatus());
    }

    // =========================================================================
    // getTransactionHistory
    // =========================================================================

    @Test
    @DisplayName("getTransactionHistory returns all transactions when range covers today")
    void getTransactionHistory_todayRange_returnsAll() {
        Account account = bank.openAccount("Aaron", AccountType.CHECKING, 500.00);
        bank.deposit(account.getAccountNumber(), 100.00);
        bank.withdraw(account.getAccountNumber(), 50.00);
        List<Transaction> history = bank.getTransactionHistory(
                account.getAccountNumber(), LocalDate.now(), LocalDate.now());
        assertEquals(3, history.size()); // opening + deposit + withdrawal
    }

    @Test
    @DisplayName("getTransactionHistory returns empty list for past date range")
    void getTransactionHistory_pastRange_returnsEmpty() {
        Account account = bank.openAccount("Beth", AccountType.CHECKING, 500.00);
        bank.deposit(account.getAccountNumber(), 100.00);
        LocalDate yesterday = LocalDate.now().minusDays(1);
        List<Transaction> history = bank.getTransactionHistory(
                account.getAccountNumber(), yesterday.minusDays(7), yesterday);
        assertTrue(history.isEmpty());
    }

    // =========================================================================
    // applyMonthlyInterest
    // =========================================================================

    @Test
    @DisplayName("applyMonthlyInterest adds 2% to SAVINGS balance and records INTEREST transaction")
    void applyMonthlyInterest_savings_adds2Percent() {
        Account savings = bank.openAccount("Carl", AccountType.SAVINGS, 1000.00);
        bank.applyMonthlyInterest();
        assertEquals(1020.00, savings.getBalance(), 0.001);
        // Last transaction should be INTEREST
        List<Transaction> history = savings.getTransactionHistory();
        Transaction last = history.get(history.size() - 1);
        assertEquals(TransactionType.INTEREST, last.getType());
        assertEquals(20.00, last.getAmount(), 0.001);
    }

    @Test
    @DisplayName("applyMonthlyInterest does NOT change CHECKING balance")
    void applyMonthlyInterest_checking_noChange() {
        Account checking = bank.openAccount("Dana", AccountType.CHECKING, 500.00);
        bank.applyMonthlyInterest();
        assertEquals(500.00, checking.getBalance(), 0.001);
    }

    @Test
    @DisplayName("applyMonthlyInterest resets monthlyTransactionCount on all accounts")
    void applyMonthlyInterest_resetsMonthlyCounters() {
        Account checking = bank.openAccount("Ella", AccountType.CHECKING, 1000.00);
        bank.withdraw(checking.getAccountNumber(), 50.00);
        bank.withdraw(checking.getAccountNumber(), 50.00);
        assertEquals(2, checking.getMonthlyTransactionCount());
        bank.applyMonthlyInterest();
        assertEquals(0, checking.getMonthlyTransactionCount());
    }

    // =========================================================================
    // generateMonthlyStatement — smoke test (no exception)
    // =========================================================================

    @Test
    @DisplayName("generateMonthlyStatement runs without throwing")
    void generateMonthlyStatement_noException() {
        Account account = bank.openAccount("Fred", AccountType.CHECKING, 300.00);
        bank.deposit(account.getAccountNumber(), 100.00);
        bank.withdraw(account.getAccountNumber(), 50.00);
        assertDoesNotThrow(() -> bank.generateMonthlyStatement(account.getAccountNumber()));
    }
}
