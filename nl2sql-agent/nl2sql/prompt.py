"""Builds the schema-grounded prompt sent to LLM-backed providers."""

from __future__ import annotations

from nl2sql.schema import Schema

SYSTEM_INSTRUCTIONS = """You are a careful data analyst that translates natural language questions \
into a single {dialect} SQL query.

Rules you MUST follow:
1. Only use tables and columns that appear in the provided schema. Never invent names.
2. Only generate a single read-only SELECT statement. Never generate INSERT, UPDATE, DELETE, \
DROP, ALTER, CREATE, TRUNCATE, ATTACH, PRAGMA, or multiple statements.
3. Prefer explicit column lists over `SELECT *` when the question implies specific fields.
4. Use JOINs (based on the foreign keys in the schema) instead of nested subqueries when relating \
two tables.
5. Return ONLY the SQL query, with no explanation and no markdown code fences.
"""


def build_prompt(question: str, schema: Schema, dialect: str = "sqlite") -> tuple[str, str]:
    """Return a ``(system_prompt, user_prompt)`` pair for a chat-completion style LLM call."""
    system_prompt = SYSTEM_INSTRUCTIONS.format(dialect=dialect)
    user_prompt = (
        f"Database schema:\n{schema.to_ddl()}\n\n"
        f"Question: {question}\n\n"
        "SQL query:"
    )
    return system_prompt, user_prompt
