"""A dependency-free, offline SQL generator based on pattern matching.

This is **not** a general natural-language-understanding engine. It exists so
that:

* the agent is fully usable (and its tests fully deterministic) without an
  API key or network access, and
* there is a safe, predictable fallback when :class:`~nl2sql.providers.openai_provider.OpenAIProvider`
  is unavailable or misconfigured.

It recognizes a curated set of common analytical question shapes: counts,
listings (optionally filtered), aggregates (avg/sum/min/max), "top N" /
superlative rankings, and simple "group by" breakdowns -- resolving joins
automatically from the schema's foreign keys. For anything more open-ended,
plug in :class:`~nl2sql.providers.openai_provider.OpenAIProvider` instead.
"""

from __future__ import annotations

import re
from dataclasses import dataclass
from typing import Optional

from nl2sql.providers.base import LLMProvider
from nl2sql.schema import Column, Schema, Table

_COUNT_WORDS = ("how many", "count of", "number of", "count the")
_AVG_WORDS = ("average", "avg", "mean")
_SUM_WORDS = ("total", "sum of", "sum")
_MAX_WORDS = ("highest", "maximum", "max", "most", "largest", "greatest")
_MIN_WORDS = ("lowest", "minimum", "min", "least", "smallest")
_VALUE_QUESTION_PREFIXES = ("what is", "what's", "what was")

_NUMERIC_COMPARATORS = [
    (r"(?:greater than or equal to|at least|no less than|>=)\s+([\-]?\d+(?:\.\d+)?)", ">="),
    (r"(?:less than or equal to|at most|no more than|<=)\s+([\-]?\d+(?:\.\d+)?)", "<="),
    (r"(?:greater than|more than|over|above|>)\s+([\-]?\d+(?:\.\d+)?)", ">"),
    (r"(?:less than|under|below|<)\s+([\-]?\d+(?:\.\d+)?)", "<"),
    (r"(?:equal to|equals|=)\s+([\-]?\d+(?:\.\d+)?)", "="),
]

_DATE_COMPARATORS = [
    (r"(?:after|since|from)\s+(\d{4}-\d{2}-\d{2})", ">"),
    (r"(?:before|until|up to)\s+(\d{4}-\d{2}-\d{2})", "<"),
    (r"(?:^|\s)on\s+(\d{4}-\d{2}-\d{2})", "="),
]

# Extra trigger phrases for columns, keyed by column name (case-insensitive).
# This is what lets phrasing like "highest paid" resolve to a `salary` column,
# or "hired after" resolve to a `hire_date` column, without hardcoding a full
# NLU pipeline. Callers can extend/override this via
# ``RuleBasedProvider(extra_synonyms=...)``.
_DEFAULT_COLUMN_SYNONYMS: dict[str, list[str]] = {
    "salary": ["paid", "pay", "wage", "wages", "compensation", "earning", "earnings"],
    "hire_date": ["hired", "joined", "hire date", "join date", "started", "start date"],
    "budget": ["cost", "spend", "spending", "funded"],
}


def _singular(word: str) -> str:
    if word.endswith("ies"):
        return word[:-3] + "y"
    if word.endswith("ses"):
        return word[:-2]
    if word.endswith("s") and not word.endswith("ss"):
        return word[:-1]
    return word


def _table_synonyms(table: Table) -> set[str]:
    name = table.name.lower().replace("_", " ")
    synonyms = {name, _singular(name)}
    for word in name.split():
        synonyms.add(word)
        synonyms.add(_singular(word))
    return synonyms


def _find_mentioned_table(question: str, schema: Schema) -> Optional[Table]:
    """Return the table whose name/synonym appears *earliest* in the question.

    Earliest-occurrence (rather than longest-match) best captures the grammatical
    subject of typical analytical questions, e.g. in "employees in the Engineering
    department" the subject is `employees`, even though "department" is a longer match.
    """
    best: Optional[Table] = None
    best_pos = len(question) + 1
    for table in schema.tables:
        for syn in _table_synonyms(table):
            if not syn:
                continue
            match = re.search(rf"\b{re.escape(syn)}\b", question)
            if match and match.start() < best_pos:
                best = table
                best_pos = match.start()
    return best


def _find_mentioned_column(
    question: str,
    table: Table,
    synonyms: dict[str, list[str]],
    exclude: tuple[str, ...] = (),
) -> Optional[Column]:
    best: Optional[Column] = None
    best_len = 0
    for col in table.columns:
        if col.name.lower() in exclude:
            continue
        candidates = [col.name.lower().replace("_", " ")]
        candidates.extend(synonyms.get(col.name.lower(), []))
        for needle in candidates:
            if needle and re.search(rf"\b{re.escape(needle)}\b", question):
                if len(needle) > best_len:
                    best = col
                    best_len = len(needle)
    return best


def _find_metric_column(
    question: str, table: Table, synonyms: dict[str, list[str]]
) -> Optional[Column]:
    """Like :func:`_find_mentioned_column`, but ignores plain identifier columns
    (e.g. ``name``) that are handled separately as equality filters rather than
    aggregation/ranking/comparison targets."""
    return _find_mentioned_column(question, table, synonyms, exclude=("name",))


def _numeric_columns(table: Table) -> list[Column]:
    numeric_types = ("int", "real", "float", "double", "numeric", "decimal")
    return [c for c in table.columns if any(t in c.type.lower() for t in numeric_types)]


def _quoted_value(question: str) -> Optional[str]:
    match = re.search(r"['\"]([^'\"]+)['\"]", question)
    return match.group(1) if match else None


def _named_value(question: str) -> Optional[str]:
    match = re.search(
        r"(?:named|called|with the name)\s+([A-Za-z0-9][A-Za-z0-9 _\-]*?)(?:[.?!]|$)", question
    )
    return match.group(1).strip() if match else None


def _related_table_value(question: str, related: Table) -> Optional[str]:
    """Extract a value from patterns like 'in the Engineering department' or
    'does the Engineering department have', by anchoring on the related table's
    own name/synonyms rather than matching any arbitrary noun after 'in'."""
    nouns = sorted((s for s in _table_synonyms(related) if s), key=len, reverse=True)
    if not nouns:
        return None
    noun_pattern = "|".join(re.escape(n) for n in nouns)
    for template in (
        rf"\bthe\s+([A-Za-z][A-Za-z0-9 &\-]*?)\s+(?:{noun_pattern})\b",
        rf"\bin(?: the)?\s+([A-Za-z][A-Za-z0-9 &\-]*?)\s+(?:{noun_pattern})\b",
    ):
        match = re.search(template, question)
        if match:
            return match.group(1).strip()
    return None


def _extract_filter_value(question: str, related: Optional[Table] = None) -> Optional[str]:
    value = _quoted_value(question) or _named_value(question)
    if value or related is None:
        return value
    return _related_table_value(question, related)


def _extract_limit(question: str) -> Optional[int]:
    match = re.search(r"\btop\s+(\d+)\b", question) or re.search(r"\bfirst\s+(\d+)\b", question)
    return int(match.group(1)) if match else None


@dataclass
class _JoinPlan:
    join_table: Table
    on_clause: str


def _plan_join(schema: Schema, primary: Table, other: Table) -> Optional[_JoinPlan]:
    fk = schema.find_foreign_key_to(primary.name, other.name)
    if fk:
        return _JoinPlan(
            join_table=other,
            on_clause=f"{primary.name}.{fk.column} = {other.name}.{fk.references_column}",
        )
    fk = schema.find_foreign_key_to(other.name, primary.name)
    if fk:
        return _JoinPlan(
            join_table=other,
            on_clause=f"{other.name}.{fk.column} = {primary.name}.{fk.references_column}",
        )
    return None


class NoRuleMatchedError(Exception):
    """Raised when the rule-based provider cannot confidently handle a question."""


class RuleBasedProvider(LLMProvider):
    """Pattern-matching SQL generator that requires no network access or API key."""

    name = "rule_based"

    def __init__(self, extra_synonyms: Optional[dict[str, list[str]]] = None):
        self.column_synonyms = dict(_DEFAULT_COLUMN_SYNONYMS)
        if extra_synonyms:
            for col, words in extra_synonyms.items():
                self.column_synonyms.setdefault(col.lower(), [])
                self.column_synonyms[col.lower()].extend(words)

    def generate(self, question: str, schema: Schema, dialect: str = "sqlite") -> str:
        q = question.strip().lower().rstrip("?!.")

        primary = _find_mentioned_table(q, schema)
        if primary is None:
            raise NoRuleMatchedError(
                f"Could not identify which table the question refers to: {question!r}. "
                "Mention a table name explicitly, or configure an LLM-backed provider "
                "(e.g. OpenAIProvider) for open-ended questions."
            )

        select_clause, from_clause, where_clause, group_by, order_by, limit = self._plan_query(
            q, question, schema, primary
        )

        sql = f"SELECT {select_clause} FROM {from_clause}"
        if where_clause:
            sql += f" WHERE {where_clause}"
        if group_by:
            sql += f" GROUP BY {group_by}"
        if order_by:
            sql += f" ORDER BY {order_by}"
        if limit is not None:
            sql += f" LIMIT {limit}"
        return sql + ";"

    # ------------------------------------------------------------------
    def _plan_query(self, q: str, original_question: str, schema: Schema, primary: Table):
        from_clause = primary.name
        where_clause = ""
        group_by = ""
        order_by = ""
        limit = _extract_limit(q)
        is_value_question = any(q.startswith(p) for p in _VALUE_QUESTION_PREFIXES)

        related: Optional[Table] = None
        for table in schema.tables:
            if table.name.lower() == primary.name.lower():
                continue
            for syn in _table_synonyms(table):
                if syn and re.search(rf"\b{re.escape(syn)}\b", q):
                    related = table
                    break
            if related:
                break

        join_plan = _plan_join(schema, primary, related) if related else None
        if join_plan:
            from_clause = f"{primary.name} JOIN {join_plan.join_table.name} ON {join_plan.on_clause}"
        row_select = f"{primary.name}.*" if join_plan else "*"

        # ---- GROUP BY: "... per department" / "... by department" / "for/in each department"
        group_col: Optional[Column] = None
        if re.search(r"\b(?:per|by|for each|in each|each)\s+[a-z_ ]+", q) and related:
            group_col = related.get_column("name") or _find_mentioned_column(
                q, related, self.column_synonyms
            )
        if group_col:
            group_by = f"{related.name}.{group_col.name}"

        # ---- Aggregations vs. rankings vs. plain listings
        agg_col = _find_metric_column(q, primary, self.column_synonyms)
        numeric_cols = _numeric_columns(primary)
        default_numeric = numeric_cols[0] if numeric_cols else None

        has_count = any(w in q for w in _COUNT_WORDS)
        has_avg = any(w in q for w in _AVG_WORDS)
        has_sum = any(w in q for w in _SUM_WORDS)
        has_max = any(w in q for w in _MAX_WORDS)
        has_min = any(w in q for w in _MIN_WORDS)

        if has_count:
            select_clause = "COUNT(*)" if not group_by else f"{group_by}, COUNT(*)"
        elif has_avg:
            select_clause = self._agg_select("AVG", agg_col or default_numeric, group_by)
        elif has_sum:
            select_clause = self._agg_select("SUM", agg_col or default_numeric, group_by)
        elif (has_max or has_min) and is_value_question:
            func = "MAX" if has_max else "MIN"
            select_clause = self._agg_select(func, agg_col or default_numeric, group_by)
        elif (has_max or has_min) or limit is not None:
            # Superlative/ranking question (e.g. "top 3 highest paid employees",
            # "who is the lowest paid employee?") -> ORDER BY ... LIMIT N.
            select_clause = row_select
            rank_col = agg_col or default_numeric
            if rank_col:
                direction = "ASC" if has_min else "DESC"
                col_ref = f"{primary.name}.{rank_col.name}" if join_plan else rank_col.name
                order_by = f"{col_ref} {direction}"
            if limit is None:
                limit = 1
        else:
            select_clause = row_select

        # ---- WHERE: comparator (numeric or date) on the mentioned primary-table column
        if agg_col is not None and not group_by:
            for pattern, op in _NUMERIC_COMPARATORS:
                match = re.search(pattern, q)
                if match:
                    col_ref = f"{primary.name}.{agg_col.name}" if join_plan else agg_col.name
                    where_clause = f"{col_ref} {op} {match.group(1)}"
                    break
            if not where_clause:
                for pattern, op in _DATE_COMPARATORS:
                    match = re.search(pattern, q)
                    if match:
                        col_ref = f"{primary.name}.{agg_col.name}" if join_plan else agg_col.name
                        where_clause = f"{col_ref} {op} '{match.group(1)}'"
                        break

        # ---- WHERE: equality filter on the *related* table (e.g. department name)
        if not where_clause and not group_by and related and join_plan:
            value = _extract_filter_value(original_question, related=related)
            name_col = related.get_column("name") or (
                related.columns[1] if len(related.columns) > 1 else None
            )
            if value and name_col:
                escaped = value.replace("'", "''")
                where_clause = f"{related.name}.{name_col.name} = '{escaped}'"

        # ---- WHERE: equality filter mentioning the primary table's own name column
        if not where_clause and not group_by and agg_col is None:
            value = _named_value(original_question) or _quoted_value(original_question)
            name_col = primary.get_column("name")
            if value and name_col:
                escaped = value.replace("'", "''")
                where_clause = f"{name_col.name} = '{escaped}'"

        return select_clause, from_clause, where_clause, group_by, order_by, limit

    @staticmethod
    def _agg_select(func: str, col: Optional[Column], group_by: str) -> str:
        expr = f"{func}(*)" if col is None else f"{func}({col.name})"
        return f"{group_by}, {expr}" if group_by else expr
