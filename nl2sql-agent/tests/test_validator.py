import pytest

from nl2sql.validator import SQLSafetyError, clean_sql, validate_sql


def test_accepts_simple_select(demo_schema):
    result = validate_sql("SELECT * FROM employees;", demo_schema)
    assert result.tables_used == {"employees"}
    assert result.warnings == []


def test_accepts_join_across_known_tables(demo_schema):
    sql = (
        "SELECT employees.name, departments.name FROM employees "
        "JOIN departments ON employees.department_id = departments.id;"
    )
    result = validate_sql(sql, demo_schema)
    assert result.tables_used == {"employees", "departments"}


@pytest.mark.parametrize(
    "sql",
    [
        "DROP TABLE employees;",
        "DELETE FROM employees;",
        "UPDATE employees SET salary = 0;",
        "INSERT INTO employees (name) VALUES ('x');",
        "ALTER TABLE employees ADD COLUMN foo TEXT;",
        "CREATE TABLE evil (id INTEGER);",
        "PRAGMA table_info(employees);",
    ],
)
def test_rejects_non_select_statements(demo_schema, sql):
    with pytest.raises(SQLSafetyError):
        validate_sql(sql, demo_schema)


def test_rejects_stacked_statements(demo_schema):
    with pytest.raises(SQLSafetyError):
        validate_sql("SELECT * FROM employees; DROP TABLE employees;", demo_schema)


def test_rejects_unknown_table(demo_schema):
    with pytest.raises(SQLSafetyError):
        validate_sql("SELECT * FROM not_a_real_table;", demo_schema)


def test_rejects_empty_sql(demo_schema):
    with pytest.raises(SQLSafetyError):
        validate_sql("   ", demo_schema)


def test_rejects_unparseable_sql(demo_schema):
    with pytest.raises(SQLSafetyError):
        validate_sql("SELEKT * FRM employees GARBAGE ((", demo_schema)


def test_clean_sql_strips_markdown_fences():
    raw = "```sql\nSELECT * FROM employees;\n```"
    assert clean_sql(raw) == "SELECT * FROM employees;"


def test_clean_sql_leaves_plain_sql_untouched():
    raw = "SELECT * FROM employees;"
    assert clean_sql(raw) == raw
