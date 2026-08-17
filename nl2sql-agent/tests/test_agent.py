from nl2sql.agent import NL2SQLAgent
from nl2sql.providers.base import LLMProvider
from nl2sql.schema import Schema


class _StaticProvider(LLMProvider):
    name = "static"

    def __init__(self, sql: str):
        self._sql = sql

    def generate(self, question, schema, dialect="sqlite"):
        return self._sql


def test_ask_executes_valid_query(demo_schema, demo_connection):
    agent = NL2SQLAgent(schema=demo_schema, connection=demo_connection)
    result = agent.ask("How many employees are there?")
    assert result.error is None
    assert result.sql == "SELECT COUNT(*) FROM employees;"
    assert result.executed
    assert result.rows == [(6,)]
    assert result.columns == ["COUNT(*)"]


def test_ask_without_execute_flag_skips_running_query(demo_schema, demo_connection):
    agent = NL2SQLAgent(schema=demo_schema, connection=demo_connection)
    result = agent.ask("Show all projects", execute=False)
    assert result.error is None
    assert not result.executed


def test_ask_reports_unsafe_sql_as_error_without_raising(demo_schema, demo_connection):
    agent = NL2SQLAgent(
        schema=demo_schema,
        provider=_StaticProvider("DROP TABLE employees;"),
        connection=demo_connection,
    )
    result = agent.ask("delete everything")
    assert result.error is not None
    assert "read-only" in result.error
    assert not result.executed


def test_ask_reports_missing_connection(demo_schema):
    agent = NL2SQLAgent(schema=demo_schema, connection=None)
    result = agent.ask("How many employees are there?")
    assert result.error == "No database connection configured; cannot execute the query."


def test_ask_reports_runtime_db_errors_gracefully(demo_schema, demo_connection):
    agent = NL2SQLAgent(
        schema=demo_schema,
        provider=_StaticProvider("SELECT this_column_does_not_exist FROM employees;"),
        connection=demo_connection,
    )
    result = agent.ask("bogus column question")
    assert result.error is not None
    assert "Database error" in result.error


def test_generate_sql_does_not_require_a_connection(demo_schema):
    agent = NL2SQLAgent(schema=demo_schema)
    result = agent.generate_sql("Show all projects")
    assert result.error is None
    assert result.sql == "SELECT * FROM projects;"


def test_schema_isolation_prevents_cross_schema_hallucination():
    schema = Schema.from_dict(
        {"tables": [{"name": "widgets", "columns": [{"name": "id", "type": "INTEGER"}]}]}
    )
    agent = NL2SQLAgent(
        schema=schema,
        provider=_StaticProvider("SELECT * FROM employees;"),
    )
    result = agent.generate_sql("anything")
    assert result.error is not None
    assert "unknown table" in result.error
