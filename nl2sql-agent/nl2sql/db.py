"""A small seeded SQLite database used for the demo, CLI, and tests."""

from __future__ import annotations

import sqlite3

_SCHEMA_SQL = """
CREATE TABLE departments (
    id INTEGER PRIMARY KEY,
    name TEXT NOT NULL
);

CREATE TABLE employees (
    id INTEGER PRIMARY KEY,
    name TEXT NOT NULL,
    department_id INTEGER NOT NULL,
    salary REAL NOT NULL,
    hire_date TEXT NOT NULL,
    FOREIGN KEY (department_id) REFERENCES departments(id)
);

CREATE TABLE projects (
    id INTEGER PRIMARY KEY,
    name TEXT NOT NULL,
    department_id INTEGER NOT NULL,
    budget REAL NOT NULL,
    FOREIGN KEY (department_id) REFERENCES departments(id)
);
"""

_SEED_SQL = """
INSERT INTO departments (id, name) VALUES
    (1, 'Engineering'),
    (2, 'Sales'),
    (3, 'Marketing');

INSERT INTO employees (id, name, department_id, salary, hire_date) VALUES
    (1, 'Alice Chen',     1, 145000, '2021-03-01'),
    (2, 'Bob Martinez',   1, 132000, '2022-07-15'),
    (3, 'Carol Williams', 2,  98000, '2020-01-10'),
    (4, 'David Lee',      2,  87000, '2023-02-20'),
    (5, 'Eve Thompson',   3, 105000, '2019-11-05'),
    (6, 'Frank Nguyen',   1, 158000, '2018-06-30');

INSERT INTO projects (id, name, department_id, budget) VALUES
    (1, 'Atlas Migration',   1, 250000),
    (2, 'Growth Campaign',   2, 120000),
    (3, 'Brand Refresh',     3,  60000),
    (4, 'Internal Tooling',  1,  90000);
"""


def build_demo_database(path: str = ":memory:") -> sqlite3.Connection:
    """Create (and seed) the demo database used by the CLI and tests."""
    conn = sqlite3.connect(path)
    conn.execute("PRAGMA foreign_keys = ON;")
    conn.executescript(_SCHEMA_SQL)
    conn.executescript(_SEED_SQL)
    conn.commit()
    return conn


def run_readonly_query(conn: sqlite3.Connection, sql: str) -> tuple[list[str], list[tuple]]:
    """Execute an already-validated, read-only SELECT and return (columns, rows)."""
    cursor = conn.execute(sql)
    columns = [d[0] for d in cursor.description] if cursor.description else []
    rows = cursor.fetchall()
    return columns, rows
