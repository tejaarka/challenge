"""Command-line interface for the natural-language-to-SQL agent.

Examples
--------
    # Uses the built-in offline rule-based provider and demo database.
    python -m nl2sql.cli "How many employees are there?"

    # Use the OpenAI-backed provider (requires OPENAI_API_KEY).
    python -m nl2sql.cli --provider openai "Which employees joined after 2022?"

    # Only print the generated SQL, don't execute it.
    python -m nl2sql.cli --no-execute "Show all projects"
"""

from __future__ import annotations

import argparse
import os
import sqlite3
import sys

from nl2sql.agent import NL2SQLAgent
from nl2sql.db import build_demo_database
from nl2sql.providers.rule_based import RuleBasedProvider
from nl2sql.schema import Schema


def _openai_provider():
    try:
        from nl2sql.providers.openai_provider import OpenAIProvider
    except ImportError as exc:
        raise RuntimeError(
            "The OpenAI provider requires the 'openai' package. Install it with "
            "`pip install openai` or `pip install nl2sql-agent[openai]`."
        ) from exc
    return OpenAIProvider()


def _build_provider(name: str):
    if name == "rule":
        return RuleBasedProvider()
    if name == "openai":
        return _openai_provider()
    if name == "auto":
        if os.environ.get("OPENAI_API_KEY"):
            return _openai_provider()
        return RuleBasedProvider()
    raise ValueError(f"Unknown provider: {name}")


def _print_table(columns: list[str], rows: list[tuple]) -> None:
    if not columns:
        print("(no columns returned)")
        return
    widths = [
        max(len(str(col)), max((len(str(r[i])) for r in rows), default=0))
        for i, col in enumerate(columns)
    ]
    header = " | ".join(col.ljust(widths[i]) for i, col in enumerate(columns))
    print(header)
    print("-+-".join("-" * w for w in widths))
    for row in rows:
        print(" | ".join(str(val).ljust(widths[i]) for i, val in enumerate(row)))
    print(f"({len(rows)} row{'s' if len(rows) != 1 else ''})")


def build_arg_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="nl2sql",
        description="Turn a natural language question into a safe, schema-aware SQL query.",
    )
    parser.add_argument("question", help="The natural language question to convert to SQL.")
    parser.add_argument(
        "--provider",
        choices=["rule", "openai", "auto"],
        default="auto",
        help="SQL-generation backend. 'auto' uses OpenAI if OPENAI_API_KEY is set, else the "
        "offline rule-based provider. Default: auto.",
    )
    parser.add_argument(
        "--db",
        default=None,
        help="Path to a SQLite database file to introspect and query. Defaults to an in-memory "
        "seeded demo database (departments/employees/projects).",
    )
    parser.add_argument(
        "--schema",
        default=None,
        help="Path to a JSON schema file (see examples/schema.json) to use instead of "
        "introspecting --db.",
    )
    parser.add_argument(
        "--no-execute",
        action="store_true",
        help="Only print the generated SQL; do not run it against the database.",
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_arg_parser().parse_args(argv)

    connection = None
    if args.schema:
        schema = Schema.from_json(args.schema)
        if args.db:
            connection = sqlite3.connect(args.db)
    elif args.db:
        connection = sqlite3.connect(args.db)
        schema = Schema.from_sqlite(connection)
    else:
        connection = build_demo_database()
        schema = Schema.from_sqlite(connection)

    try:
        provider = _build_provider(args.provider)
    except RuntimeError as exc:
        print(f"Error:    {exc}", file=sys.stderr)
        return 1

    agent = NL2SQLAgent(schema=schema, provider=provider, connection=connection)

    result = agent.ask(args.question, execute=not args.no_execute)

    print(f"Provider: {result.provider}")
    print(f"SQL:      {result.sql}")
    for warning in result.warnings:
        print(f"Warning:  {warning}")

    if result.error:
        print(f"Error:    {result.error}", file=sys.stderr)
        return 1

    if result.executed:
        print()
        _print_table(result.columns or [], result.rows or [])

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
