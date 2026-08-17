"""The top-level NL2SQLAgent that ties schema + provider + validator together."""

from __future__ import annotations

import sqlite3
from dataclasses import dataclass, field
from typing import Optional

from nl2sql.db import run_readonly_query
from nl2sql.providers.base import LLMProvider
from nl2sql.providers.rule_based import RuleBasedProvider
from nl2sql.schema import Schema
from nl2sql.validator import SQLSafetyError, validate_sql


@dataclass
class QueryResult:
    question: str
    sql: str
    provider: str
    warnings: list[str] = field(default_factory=list)
    columns: Optional[list[str]] = None
    rows: Optional[list[tuple]] = None
    error: Optional[str] = None

    @property
    def executed(self) -> bool:
        return self.rows is not None


class NL2SQLAgent:
    """Turns a natural language question into a validated SQL query, and optionally runs it.

    Parameters
    ----------
    schema:
        The database schema the agent is allowed to reference.
    provider:
        The SQL-generation backend. Defaults to :class:`RuleBasedProvider`, which
        requires no API key or network access. Pass an
        :class:`~nl2sql.providers.openai_provider.OpenAIProvider` instance for
        open-ended natural language support.
    connection:
        An optional live SQLite connection used by :meth:`ask` when
        ``execute=True``.
    dialect:
        The SQL dialect to generate/validate for (default: ``"sqlite"``).
    """

    def __init__(
        self,
        schema: Schema,
        provider: Optional[LLMProvider] = None,
        connection: Optional[sqlite3.Connection] = None,
        dialect: str = "sqlite",
    ):
        self.schema = schema
        self.provider = provider or RuleBasedProvider()
        self.connection = connection
        self.dialect = dialect

    def generate_sql(self, question: str) -> QueryResult:
        """Generate and validate SQL for ``question`` without executing it.

        Never raises: any failure (the provider couldn't handle the question,
        an API/network error, or a safety/schema violation) is surfaced on the
        returned :class:`QueryResult`'s ``error`` field instead.
        """
        try:
            raw_sql = self.provider.generate(question, self.schema, dialect=self.dialect)
        except Exception as exc:  # provider-specific failures (no rule matched, API error, ...)
            return QueryResult(
                question=question,
                sql="",
                provider=self.provider.name,
                error=str(exc),
            )

        try:
            result = validate_sql(raw_sql, self.schema, dialect=self.dialect)
        except SQLSafetyError as exc:
            return QueryResult(
                question=question,
                sql=raw_sql,
                provider=self.provider.name,
                error=str(exc),
            )
        return QueryResult(
            question=question,
            sql=result.sql,
            provider=self.provider.name,
            warnings=result.warnings,
        )

    def ask(self, question: str, execute: bool = True) -> QueryResult:
        """Generate SQL for ``question`` and, by default, execute it against ``connection``."""
        result = self.generate_sql(question)
        if result.error or not execute:
            return result
        if self.connection is None:
            result.error = "No database connection configured; cannot execute the query."
            return result
        try:
            columns, rows = run_readonly_query(self.connection, result.sql)
            result.columns = columns
            result.rows = rows
        except sqlite3.Error as exc:
            result.error = f"Database error while executing generated SQL: {exc}"
        return result
