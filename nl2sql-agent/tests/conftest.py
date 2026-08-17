import pytest

from nl2sql.db import build_demo_database
from nl2sql.schema import Schema


@pytest.fixture
def demo_connection():
    conn = build_demo_database()
    try:
        yield conn
    finally:
        conn.close()


@pytest.fixture
def demo_schema(demo_connection):
    return Schema.from_sqlite(demo_connection)
