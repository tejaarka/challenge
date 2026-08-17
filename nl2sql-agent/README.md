# NL2SQL Agent

An agent that turns a natural language question into a **safe, schema-aware SQL
query** — and, optionally, runs it and shows you the results.

```
$ nl2sql "How many employees are in each department?"
Provider: rule_based
SQL:      SELECT departments.name, COUNT(*) FROM employees JOIN departments ON employees.department_id = departments.id GROUP BY departments.name;

name        | COUNT(*)
------------+---------
Engineering | 3
Marketing   | 1
Sales       | 2
(3 rows)
```

---

## Table of Contents

- [Why this design](#why-this-design)
- [Architecture](#architecture)
- [Setup](#setup)
- [Usage](#usage)
  - [CLI](#cli)
  - [Python API](#python-api)
- [Bring your own database / schema](#bring-your-own-database--schema)
- [Providers](#providers)
- [Safety model](#safety-model)
- [Running the tests](#running-the-tests)
- [Limitations & next steps](#limitations--next-steps)

---

## Why this design

Two things matter most for a natural-language-to-SQL agent used against a real
database: it must **never invent tables/columns that don't exist**, and it must
**never run anything other than a read-only query**. Every design decision here
follows from those two constraints:

- The agent is always grounded in an explicit [`Schema`](nl2sql/schema.py) — it
  never guesses table/column names. The schema can be introspected live from a
  SQLite database (so it's always in sync) or loaded from a portable JSON file.
- Every generated query — regardless of which provider produced it — passes
  through a [`validator`](nl2sql/validator.py) that parses the SQL with
  [`sqlglot`](https://github.com/tobymao/sqlglot) and rejects anything that
  isn't a single `SELECT` statement referencing known tables. Destructive
  statements (`DROP`, `DELETE`, `UPDATE`, `INSERT`, `ALTER`, `PRAGMA`, stacked
  statements, ...) are always rejected before they ever reach the database.
- The SQL-generation step is pluggable
  ([`LLMProvider`](nl2sql/providers/base.py)). The default is a small,
  dependency-free, offline `RuleBasedProvider` that requires no API key or
  network access — this keeps the whole project runnable and fully tested
  out of the box. An `OpenAIProvider` is included for open-ended natural
  language coverage once you have an API key.

## Architecture

```
question ─▶ LLMProvider.generate(question, schema) ─▶ raw SQL text
                                                             │
                                                             ▼
                                        validator.validate_sql(sql, schema)
                                        - single statement only
                                        - SELECT-only (no DDL/DML)
                                        - every referenced table exists in schema
                                                             │
                                                             ▼
                                        NL2SQLAgent.ask(...) ─▶ QueryResult
                                                             │  (sql, columns, rows, warnings, error)
                                                             ▼
                                          (optional) execute against SQLite
```

| Module | Responsibility |
|---|---|
| `nl2sql/schema.py` | `Schema`/`Table`/`Column`/`ForeignKey` — load from a live SQLite connection, a JSON file, or a Python dict. |
| `nl2sql/prompt.py` | Builds the schema-grounded system/user prompt used by LLM-backed providers. |
| `nl2sql/providers/rule_based.py` | Offline pattern-matching SQL generator (counts, listings, filters, aggregates, "top N", "group by"). No network/API key required. |
| `nl2sql/providers/openai_provider.py` | SQL generation via the OpenAI chat completions API. |
| `nl2sql/validator.py` | Parses generated SQL with `sqlglot` and enforces the safety model described below. |
| `nl2sql/agent.py` | `NL2SQLAgent` — orchestrates generate → validate → (optionally) execute, never raises. |
| `nl2sql/db.py` | A tiny seeded demo SQLite database (`departments` / `employees` / `projects`) used by the CLI, tests, and examples. |
| `nl2sql/cli.py` | Command-line entry point. |

## Setup

Requires Python 3.9+.

```bash
cd nl2sql-agent
python3 -m venv .venv && source .venv/bin/activate   # optional but recommended
pip install -r requirements.txt

# Optional extras:
pip install openai            # only needed for the OpenAI-backed provider
pip install fastapi uvicorn   # only if you want to build a REST wrapper (see "next steps")
```

Or install as a package (registers the `nl2sql` console command):

```bash
pip install -e .
```

## Usage

### CLI

By default, the CLI uses an in-memory seeded demo database
(`departments` / `employees` / `projects`, see [`nl2sql/db.py`](nl2sql/db.py))
and the offline rule-based provider — no setup required:

```bash
python -m nl2sql.cli "How many employees are there?"
python -m nl2sql.cli "List all employees in the Engineering department"
python -m nl2sql.cli "What is the average salary of employees?"
python -m nl2sql.cli "Show the top 3 highest paid employees"
python -m nl2sql.cli "How many employees are in each department?"
python -m nl2sql.cli "List employees hired after 2022-01-01"
```

Useful flags:

```bash
# Point at your own SQLite file (schema is introspected automatically).
python -m nl2sql.cli --db /path/to/your.db "Show all projects"

# Use a portable JSON schema description instead of a live DB (see examples/schema.json).
python -m nl2sql.cli --schema examples/schema.json --no-execute "Show all projects"

# Only print the generated SQL, don't run it.
python -m nl2sql.cli --no-execute "Show all projects"

# Force a specific provider ('rule', 'openai', or 'auto' [default: OpenAI if
# OPENAI_API_KEY is set, else the offline rule-based provider]).
export OPENAI_API_KEY=sk-...
python -m nl2sql.cli --provider openai "Which employees were hired before their department's most expensive project started?"
```

### Python API

```python
from nl2sql.agent import NL2SQLAgent
from nl2sql.db import build_demo_database
from nl2sql.schema import Schema

conn = build_demo_database()          # or sqlite3.connect("your.db")
schema = Schema.from_sqlite(conn)     # always in sync with the real DB

agent = NL2SQLAgent(schema=schema, connection=conn)  # RuleBasedProvider by default
result = agent.ask("How many employees are in each department?")

print(result.sql)      # SELECT departments.name, COUNT(*) FROM employees JOIN departments ...
print(result.columns)  # ['name', 'COUNT(*)']
print(result.rows)     # [('Engineering', 3), ('Sales', 2), ('Marketing', 1)]
print(result.error)    # None on success; a human-readable message otherwise
```

`NL2SQLAgent.ask(...)` never raises — inspect `result.error` to see whether
generation, validation, or execution failed, so callers (a CLI, a Slack bot,
a web endpoint) can degrade gracefully instead of crashing on a bad or
unsupported question. Use `agent.generate_sql(question)` if you only want the
SQL without executing it.

## Bring your own database / schema

Two ways to plug in your own data:

1. **Live SQLite database** — `Schema.from_sqlite(conn)` introspects tables,
   columns, and foreign keys directly from `sqlite_master` / `PRAGMA`, so the
   schema seen by the agent can never drift from the real database.
2. **Portable JSON schema** (e.g. to describe a Postgres/MySQL database you
   don't want to connect to directly, or to add human-readable column
   descriptions that improve LLM prompting) — see
   [`examples/schema.json`](examples/schema.json) for the format, loaded via
   `Schema.from_json(path)`.

The validator and prompt builder work off of `Schema` either way; only the
execution step (`agent.ask(..., execute=True)`) requires a live `sqlite3`
connection today (see [Limitations](#limitations--next-steps) for extending
this to other databases).

## Providers

| Provider | Needs | Coverage |
|---|---|---|
| `RuleBasedProvider` (default) | Nothing — pure Python, offline. | A curated set of common analytical question shapes: counts ("how many..."), listings with filters ("employees in the Engineering department", "employees named X"), aggregates (avg/sum/min/max), "top N" and superlative rankings ("highest paid", "lowest budget"), simple group-bys ("... per department"), and numeric/date comparators ("hired after 2022-01-01", "salary greater than 100000"). Joins are resolved automatically from the schema's foreign keys. |
| `OpenAIProvider` | `OPENAI_API_KEY` env var (or pass `api_key=`) + `pip install openai`. | Open-ended natural language, using a schema-grounded prompt (see [`nl2sql/prompt.py`](nl2sql/prompt.py)) that instructs the model to only use real tables/columns and to emit read-only SQL. Still passes through the same validator as every other provider. |

Adding a new provider (e.g. Anthropic, a local model, a different framework)
means implementing one method:

```python
from nl2sql.providers.base import LLMProvider

class MyProvider(LLMProvider):
    name = "my_provider"

    def generate(self, question: str, schema: Schema, dialect: str = "sqlite") -> str:
        ...  # return raw SQL text; the agent handles cleanup + validation
```

The rule-based provider's column recognition (e.g. mapping "paid"/"wage" to a
`salary` column, or "hired"/"joined" to a `hire_date` column) is configurable:

```python
RuleBasedProvider(extra_synonyms={"salary": ["comp"], "budget": ["allocation"]})
```

## Safety model

Every query — from any provider — is checked by
[`validate_sql`](nl2sql/validator.py) before it is returned or executed:

- **Single statement only.** Stacked statements (`SELECT ...; DROP TABLE ...;`)
  are rejected outright, closing the classic SQL-injection-via-LLM vector.
- **Read-only only.** `INSERT`, `UPDATE`, `DELETE`, `DROP`, `ALTER`, `CREATE`,
  `TRUNCATE`, `MERGE`, `ATTACH`, and backend commands (`PRAGMA`, etc.) are all
  rejected — only `SELECT` (and `UNION`s of `SELECT`s) are allowed.
  Parsing is done with `sqlglot`, not string matching, so this can't be
  bypassed with comments, casing tricks, or whitespace.
  See [`tests/test_validator.py`](tests/test_validator.py) for the full set of
  attack patterns this blocks.
- **Schema-grounded.** Every table referenced in the query must exist in the
  `Schema` passed to the agent — an LLM hallucinating a table name (or a
  request mistakenly aimed at the wrong schema) is caught before execution.
- **No raising on bad input.** `NL2SQLAgent.ask(...)` never throws; failures
  at any stage are captured on `QueryResult.error` for the caller to handle.

Note: validation guarantees the *shape* of the SQL is safe (read-only, known
tables), but does not enforce row/column-level access control. If different
users should see different data, filter the schema you construct per-user
(e.g. only expose the tables/columns they're allowed to query) and apply your
own row-level security at the database layer.

## Running the tests

```bash
pip install -r requirements.txt
python -m pytest
```

The `openai`-dependent tests in `tests/test_openai_provider.py` use a fake
client (no network calls) and are automatically skipped if the `openai`
package isn't installed.

## Limitations & next steps

- **`RuleBasedProvider` is a curated fallback, not general NLU.** It's
  intentionally scoped to common analytical phrasing patterns so it stays
  predictable, testable, and dependency-free. Genuinely open-ended questions
  need `OpenAIProvider` (or another LLM-backed provider).
- **Execution currently targets SQLite only** (`nl2sql/db.py`). Generalizing
  `agent.ask(execute=True)` to Postgres/MySQL/etc. mainly means swapping the
  connection object and `run_readonly_query`'s cursor handling, and adjusting
  `dialect` passed through generation/validation — the schema, prompt, and
  validator layers are already dialect-parameterized via `sqlglot`.
- **No caching/memoization of repeated questions** — worth adding if this is
  wrapped in a chat surface (Slack/Teams) with a shared FAQ pattern.
- **No row/column-level access control** — see the note in
  [Safety model](#safety-model) above.
- **Natural next step for a team tool:** wrap `NL2SQLAgent` in a small
  FastAPI/Slack-bot layer so it can be queried directly from chat, with the
  generated SQL always shown alongside the results for transparency and easy
  human review.
