"""Database schema representation used to ground the agent's SQL generation.

The agent never invents table or column names: every prompt sent to an LLM
provider is grounded in a :class:`Schema` instance, and every generated query
is validated against that same schema before it is returned to the caller.
"""

from __future__ import annotations

import json
import sqlite3
from dataclasses import dataclass, field
from typing import Optional


@dataclass(frozen=True)
class ForeignKey:
    """A foreign key from a column on the owning table to another table/column."""

    column: str
    references_table: str
    references_column: str


@dataclass(frozen=True)
class Column:
    name: str
    type: str = "TEXT"
    primary_key: bool = False
    nullable: bool = True
    description: str = ""


@dataclass(frozen=True)
class Table:
    name: str
    columns: tuple[Column, ...]
    foreign_keys: tuple[ForeignKey, ...] = field(default_factory=tuple)
    description: str = ""

    def column_names(self) -> list[str]:
        return [c.name for c in self.columns]

    def has_column(self, name: str) -> bool:
        return name.lower() in {c.name.lower() for c in self.columns}

    def get_column(self, name: str) -> Optional[Column]:
        for c in self.columns:
            if c.name.lower() == name.lower():
                return c
        return None


class Schema:
    """A collection of tables, indexed for fast lookup by name."""

    def __init__(self, tables: list[Table]):
        self._tables: dict[str, Table] = {t.name.lower(): t for t in tables}

    @property
    def tables(self) -> list[Table]:
        return list(self._tables.values())

    def table_names(self) -> list[str]:
        return [t.name for t in self._tables.values()]

    def has_table(self, name: str) -> bool:
        return name.lower() in self._tables

    def get_table(self, name: str) -> Optional[Table]:
        return self._tables.get(name.lower())

    def find_foreign_key_to(self, from_table: str, to_table: str) -> Optional[ForeignKey]:
        """Find a foreign key on ``from_table`` that references ``to_table``."""
        table = self.get_table(from_table)
        if table is None:
            return None
        for fk in table.foreign_keys:
            if fk.references_table.lower() == to_table.lower():
                return fk
        return None

    def all_column_names(self) -> set[str]:
        names: set[str] = set()
        for table in self._tables.values():
            names.update(c.name.lower() for c in table.columns)
        return names

    # ------------------------------------------------------------------
    # Construction helpers
    # ------------------------------------------------------------------
    @classmethod
    def from_dict(cls, data: dict) -> "Schema":
        tables = []
        for t in data["tables"]:
            columns = tuple(
                Column(
                    name=c["name"],
                    type=c.get("type", "TEXT"),
                    primary_key=c.get("primary_key", False),
                    nullable=c.get("nullable", True),
                    description=c.get("description", ""),
                )
                for c in t["columns"]
            )
            foreign_keys = tuple(
                ForeignKey(
                    column=fk["column"],
                    references_table=fk["references_table"],
                    references_column=fk["references_column"],
                )
                for fk in t.get("foreign_keys", [])
            )
            tables.append(
                Table(
                    name=t["name"],
                    columns=columns,
                    foreign_keys=foreign_keys,
                    description=t.get("description", ""),
                )
            )
        return cls(tables)

    @classmethod
    def from_json(cls, path: str) -> "Schema":
        with open(path, "r", encoding="utf-8") as fh:
            return cls.from_dict(json.load(fh))

    @classmethod
    def from_sqlite(cls, conn: sqlite3.Connection) -> "Schema":
        """Introspect a live SQLite connection and build a :class:`Schema` from it.

        This keeps the schema fed to the agent perfectly in sync with the
        actual database it will query, instead of relying on a hand-written
        (and easily stale) description.
        """
        cur = conn.cursor()
        cur.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'")
        table_names = [row[0] for row in cur.fetchall()]

        tables = []
        for table_name in table_names:
            cur.execute(f"PRAGMA table_info('{table_name}')")
            columns = tuple(
                Column(
                    name=row[1],
                    type=row[2] or "TEXT",
                    nullable=not row[3],
                    primary_key=bool(row[5]),
                )
                for row in cur.fetchall()
            )

            cur.execute(f"PRAGMA foreign_key_list('{table_name}')")
            foreign_keys = tuple(
                ForeignKey(
                    column=row[3],
                    references_table=row[2],
                    references_column=row[4],
                )
                for row in cur.fetchall()
            )

            tables.append(Table(name=table_name, columns=columns, foreign_keys=foreign_keys))

        return cls(tables)

    def to_ddl(self) -> str:
        """Render the schema as CREATE TABLE-like DDL for use in LLM prompts."""
        parts = []
        for table in self.tables:
            lines = [f"CREATE TABLE {table.name} ("]
            col_lines = []
            for col in table.columns:
                bits = [f"  {col.name} {col.type}"]
                if col.primary_key:
                    bits.append("PRIMARY KEY")
                if not col.nullable and not col.primary_key:
                    bits.append("NOT NULL")
                col_lines.append(" ".join(bits))
            for fk in table.foreign_keys:
                col_lines.append(
                    f"  FOREIGN KEY ({fk.column}) REFERENCES {fk.references_table}({fk.references_column})"
                )
            lines.append(",\n".join(col_lines))
            lines.append(");")
            table_ddl = "\n".join(lines)
            if table.description:
                table_ddl = f"-- {table.description}\n{table_ddl}"
            parts.append(table_ddl)
        return "\n\n".join(parts)
