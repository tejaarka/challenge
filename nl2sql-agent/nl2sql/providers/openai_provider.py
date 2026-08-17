"""LLM-backed SQL generation using the OpenAI chat completions API.

This module intentionally fails fast with a clear error at *use* time (not
import time beyond the ``openai`` import itself) when no API key is
configured, so the rest of the package stays usable without any network
access or credentials -- see :class:`nl2sql.providers.rule_based.RuleBasedProvider`
for the offline fallback used by default in this repository's tests and demo.
"""

from __future__ import annotations

import os

from openai import OpenAI

from nl2sql.prompt import build_prompt
from nl2sql.providers.base import LLMProvider
from nl2sql.schema import Schema


class OpenAIProvider(LLMProvider):
    name = "openai"

    def __init__(self, model: str = "gpt-4o-mini", api_key: str | None = None, client: OpenAI | None = None):
        self.model = model
        self._api_key = api_key or os.environ.get("OPENAI_API_KEY")
        self._client = client

    def _get_client(self) -> OpenAI:
        if self._client is not None:
            return self._client
        if not self._api_key:
            raise RuntimeError(
                "OPENAI_API_KEY is not set. Export it as an environment variable, or pass "
                "api_key=... / client=... explicitly when constructing OpenAIProvider."
            )
        self._client = OpenAI(api_key=self._api_key)
        return self._client

    def generate(self, question: str, schema: Schema, dialect: str = "sqlite") -> str:
        system_prompt, user_prompt = build_prompt(question, schema, dialect=dialect)
        client = self._get_client()
        response = client.chat.completions.create(
            model=self.model,
            temperature=0,
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_prompt},
            ],
        )
        return response.choices[0].message.content or ""
