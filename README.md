# Intuit Build Challenge

Two standalone Java assignments demonstrating object-oriented design, business rule enforcement, and unit testing.

---

## Table of Contents

- [Project Structure](#project-structure)
- [Prerequisites](#prerequisites)
- [Setup & Build](#setup--build)
- [Assignment 1 — Bank Account System](#assignment-1--bank-account-system)
- [Assignment 2 — Student GradeBook](#assignment-2--student-gradebook)
- [Running the Demos](#running-the-demos)
- [Running the Tests](#running-the-tests)
- [Sample Output](#sample-output)
- [Assumptions & Design Decisions](#assumptions--design-decisions)

---

## Project Structure

```
intuit-build-challenge/
├── pom.xml                                        Maven build (Java 11, JUnit 5.10)
├── lib/
│   └── junit-standalone.jar                       JUnit 5 standalone launcher (no Maven needed)
├── out/                                           Compiled .class files (after build)
├── src/
│   ├── main/java/com/intuit/
│   │   ├── bank/
│   │   │   ├── enums/
│   │   │   │   ├── AccountType.java               CHECKING | SAVINGS
│   │   │   │   ├── TransactionType.java           DEPOSIT | WITHDRAWAL | TRANSFER_DEBIT | TRANSFER_CREDIT | INTEREST
│   │   │   │   └── TransactionStatus.java         SUCCESS | FAILED
│   │   │   ├── models/
│   │   │   │   ├── Account.java                   Account state + transaction history
│   │   │   │   └── Transaction.java               Immutable transaction record
│   │   │   ├── interfaces/
│   │   │   │   └── BankOperations.java            Service contract
│   │   │   └── service/
│   │   │       └── Bank.java                      Full business rule implementation
│   │   ├── gradebook/
│   │   │   ├── enums/
│   │   │   │   ├── GradeCategory.java             HOMEWORK | QUIZZES | MIDTERM | FINAL_EXAM (with weights)
│   │   │   │   └── LetterGrade.java               A–F with GPA points + fromPercentage() factory
│   │   │   ├── models/
│   │   │   │   ├── Assignment.java                Single graded item
│   │   │   │   ├── Course.java                    Category averaging + weight re-normalization
│   │   │   │   └── Student.java                   Student with enrolled courses map
│   │   │   ├── interfaces/
│   │   │   │   └── GradeBookOperations.java       Service contract
│   │   │   └── service/
│   │   │       └── GradeBook.java                 Full grade calculation implementation
│   │   └── demo/
│   │       ├── BankDemo.java                      4 accounts, 25+ transactions, all edge cases
│   │       └── GradeBookDemo.java                 3 students, 8 course enrollments, all edge cases
│   └── test/java/com/intuit/
│       ├── bank/
│       │   └── BankTest.java                      31 unit tests
│       └── gradebook/
│           └── GradeBookTest.java                 30 unit tests
```

---

## Prerequisites

| Tool | Version | Notes |
|------|---------|-------|
| Java JDK | 11 or higher | Must be on your PATH (`java -version` to verify) |
| Maven (optional) | 3.x | Only needed for `mvn` commands; all steps below also work with plain `javac` |

No other runtime dependencies are required. The JUnit 5 standalone JAR is already included in `lib/`.

---

## Setup & Build

### Option A — Using plain `javac` (no Maven required)

```powershell
# From the project root
$src = "src\main\java"
$out = "out"
New-Item -ItemType Directory -Force -Path $out | Out-Null
$files = Get-ChildItem -Path $src -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
javac -d $out -sourcepath $src $files
```

### Option B — Using Maven

```bash
mvn compile
```

---

## Assignment 1 — Bank Account System

### Classes

| Class | Package | Responsibility |
|-------|---------|---------------|
| `AccountType` | `bank.enums` | CHECKING / SAVINGS constants |
| `TransactionType` | `bank.enums` | DEPOSIT, WITHDRAWAL, TRANSFER_DEBIT, TRANSFER_CREDIT, INTEREST |
| `TransactionStatus` | `bank.enums` | SUCCESS / FAILED |
| `Transaction` | `bank.models` | Immutable record of one transaction attempt |
| `Account` | `bank.models` | Holds balance, history, monthly counters |
| `BankOperations` | `bank.interfaces` | Service contract (8 methods) |
| `Bank` | `bank.service` | All business logic |

### Business Rules

**CHECKING accounts**
- No minimum balance.
- First 10 debit transactions per month are free.
- From the 11th debit onward, a `$2.50` fee is applied per transaction.
- The fee is recorded as a separate `WITHDRAWAL` transaction for transparency.

**SAVINGS accounts**
- Minimum balance of `$100` must be maintained after any withdrawal.
- Earns `2%` monthly interest when `applyMonthlyInterest()` is called.
- Maximum `5` withdrawal/transfer-debit transactions per month.

**All accounts**
- Every transaction attempt is recorded — including failures (status = `FAILED` with reason).
- `closeAccount()` succeeds only when the balance is exactly `$0.00`.
- `transfer()` is atomic: if the debit side fails, no credit is applied.

---

## Assignment 2 — Student GradeBook

### Classes

| Class | Package | Responsibility |
|-------|---------|---------------|
| `GradeCategory` | `gradebook.enums` | HOMEWORK(20%) QUIZZES(20%) MIDTERM(25%) FINAL_EXAM(35%) |
| `LetterGrade` | `gradebook.enums` | A–F with GPA points and `fromPercentage()` |
| `Assignment` | `gradebook.models` | Single graded item with pointsEarned / pointsPossible |
| `Course` | `gradebook.models` | Category averaging and weight re-normalization |
| `Student` | `gradebook.models` | Student with ordered map of enrolled courses |
| `GradeBookOperations` | `gradebook.interfaces` | Service contract (7 methods) |
| `GradeBook` | `gradebook.service` | Full grade and GPA calculation logic |

### Grade Calculation

```
Category average  = mean(pointsEarned / pointsPossible × 100) for all assignments in that category
Course grade      = Σ(categoryAverage × categoryWeight) / Σ(present categoryWeights)
Letter grade      ≥90 → A  |  ≥80 → B  |  ≥70 → C  |  ≥60 → D  |  <60 → F
GPA               = Σ(gpaPoints × creditHours) / Σ(creditHours)
```

---

## Running the Demos

### Bank Demo

```powershell
# After compiling to out/
java -cp out com.intuit.demo.BankDemo
```

**What it demonstrates:**
- Opens 2 CHECKING and 2 SAVINGS accounts
- Basic deposits and withdrawals
- Transfers between accounts
- CHECKING fee trigger (transaction 11 incurs `$2.50`)
- FAILED: insufficient funds
- FAILED: SAVINGS minimum-balance violation
- FAILED: SAVINGS monthly withdrawal cap (5 max)
- FAILED: close account with non-zero balance
- Month-end interest processing and counter reset
- Transaction history filtering by date range
- Full monthly statements for all 4 accounts

### GradeBook Demo

```powershell
java -cp out com.intuit.demo.GradeBookDemo
```

**What it demonstrates:**
- 3 students enrolled across 8 course-sections
- Full category breakdowns and assignment listings
- Missing FINAL_EXAM (Alice/ENG101) → excluded, weights re-normalized over 3 categories
- Missing QUIZZES + MIDTERM (Carol/HIST101) → excluded, only 2 categories present, re-normalized
- Grades spanning A through F across all students
- Credit-hour-weighted GPA calculation
- Full formatted academic transcripts

---

## Running the Tests

### With the included JUnit standalone JAR (no Maven required)

```powershell
# 1. Compile main sources (if not already done)
$root = "c:\path\to\intuit-build-challenge"
$src  = "$root\src\main\java"
$out  = "$root\out"
$lib  = "$root\lib\junit-standalone.jar"
New-Item -ItemType Directory -Force -Path $out | Out-Null
$mainFiles = Get-ChildItem -Path $src -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
javac -d $out -sourcepath $src $mainFiles

# 2. Compile test sources
$testSrc   = "$root\src\test\java"
$testFiles = Get-ChildItem -Path $testSrc -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
javac -cp "$out;$lib" -d $out $testFiles

# 3. Run all tests
java -jar $lib --classpath $out --scan-classpath
```

### With Maven

```bash
mvn test
```

### Expected test results

```
61 tests found
61 tests successful
 0 tests failed
```

---

## Sample Output

### Bank Demo (excerpt)

```
────────────────────────────────────────────────────────────
  SECTION 3 — CHECKING FEE TRIGGER (after 10 free debits)
────────────────────────────────────────────────────────────
  [AAD060A0] SUCCESS | WITHDRAWAL $10.00 | Balance: $990.00
  ...
  [AAD060A0] SUCCESS | WITHDRAWAL $10.00 | Balance: $900.00
  [AAD060A0] Monthly transaction fee applied: -$2.50
  [AAD060A0] SUCCESS | WITHDRAWAL $20.00 | Balance: $877.50

────────────────────────────────────────────────────────────
  SECTION 5 — FAILURE: SAVINGS MINIMUM BALANCE ($100)
────────────────────────────────────────────────────────────
  [4C04EA1D] FAILED | WITHDRAWAL $550.00 | Balance: $600.00
             REASON: SAVINGS minimum balance of $100.00 would be violated (would leave $50.00).

────────────────────────────────────────────────────────────
  SECTION 8 — MONTH-END: APPLY INTEREST & RESET COUNTERS
────────────────────────────────────────────────────────────
  Interest applied to 4C04EA1D (Carol Williams): +$9.00  New balance: $459.00
  Interest applied to 5A3D8C42 (David Lee):      +$6.00  New balance: $306.00
  Monthly counters reset for all accounts.
```

### GradeBook Demo (excerpt)

```
====================================================================
  ACADEMIC TRANSCRIPT
  Student : Alice Chen
  ID      : S001
====================================================================

  Course  : ENG101 - English Composition    Credits: 3
  ----------------------------------------------------------------
  Category          Weight   Average
  ------------------------------------
  HOMEWORK             20%    87.50%
  QUIZZES              20%    80.00%
  MIDTERM              25%    88.00%
  FINAL_EXAM           35%       N/A     ← excluded (not submitted)
  ------------------------------------
  Final Grade     : 85.38%  (B)          ← re-normalized over 65% weight

====================================================================
  Cumulative GPA  : 2.60 / 4.00
====================================================================
```

---

## Assumptions & Design Decisions

### Assignment 1 — Bank

| # | Assumption |
|---|-----------|
| 1 | Monthly counters reset **explicitly** via `applyMonthlyInterest()`, not by calendar date. This method also applies SAVINGS interest. Callers control when the billing cycle turns over. |
| 2 | A `TRANSFER` counts as one `TRANSFER_DEBIT` on the source account and one `TRANSFER_CREDIT` on the destination account. Both sides are recorded in the respective histories. |
| 3 | The CHECKING `$2.50` fee is applied from the **11th debit** onward (withdrawals + transfer debits). The fee is deducted in the same operation and recorded as a separate `WITHDRAWAL` transaction so the balance arithmetic is always traceable. |
| 4 | SAVINGS minimum balance (`$100`) is enforced **after** the full requested withdrawal amount. There is no partial withdrawal. |
| 5 | A SAVINGS `TRANSFER_DEBIT` counts toward the 5-withdrawal monthly cap, consistent with the spec's intent to limit cash outflow. |
| 6 | Every failed transaction attempt is recorded with `status = FAILED` and a human-readable `failReason`. The account balance is never modified on failure. |
| 7 | `closeAccount()` checks for `balance != 0.0` using floating-point inequality. Accounts are expected to reach exactly zero (e.g., via a controlled withdrawal), not merely "close to" zero. |
| 8 | Account numbers are randomly generated 8-character hex strings (UUID prefix) — unique per JVM run. In a production system these would be assigned from a sequence or registry. |

### Assignment 2 — GradeBook

| # | Assumption |
|---|-----------|
| 1 | **Empty categories are excluded** from the final grade calculation. Remaining category weights are re-normalized to sum to 100% before computing the weighted average. Example: if only HOMEWORK(20) + MIDTERM(25) are present, they count as 44.4% and 55.6% respectively. |
| 2 | The spec mentions "missing assignments scored as zero." This is interpreted as: if a category has zero assignments, it is **excluded** (not scored as zero), since a zero-assignment category would otherwise collapse to 0% and unfairly penalize students for categories the instructor hasn't graded yet. If an instructor wants to explicitly record a zero, they add an `Assignment` with `pointsEarned = 0`. |
| 3 | GPA is computed as `Σ(gpaPoints × creditHours) / Σ(creditHours)` using only courses the student is enrolled in. A student with no courses returns `GPA = 0.0`. |
| 4 | `Assignment.pointsPossible` must be strictly greater than zero. `pointsEarned` must be non-negative. These are validated in the `Assignment` constructor. |
| 5 | A student cannot be enrolled in the same course twice (by name). Course name is the unique key per student. |
| 6 | `GradeCategory` weights are fixed and encoded directly in the enum (HOMEWORK=20, QUIZZES=20, MIDTERM=25, FINAL_EXAM=35). They are not configurable per course, matching the spec. |
