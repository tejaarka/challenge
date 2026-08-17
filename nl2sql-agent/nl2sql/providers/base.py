"""Abstract interface every SQL-generation backend must implement."""

from __future__ import annotations

from abc import ABC, abstractmethod

from nl2sql.schema import Schema


class LLMProvider(ABC):
    """Something that can turn a natural-language question into a raw SQL string.

    Implementations should return the *raw* SQL text (markdown code fences, if
    any, are stripped by the caller). No validation is expected here -- that
    is the job of :mod:`nl2sql.validator`.
    """

    name: str = "base"

    @abstractmethod
    def generate(self, question: str, schema: Schema, dialect: str = "sqlite") -> str:
        """Generate a SQL query for ``question`` grounded in ``schema``."""
        raise NotImplementedError
