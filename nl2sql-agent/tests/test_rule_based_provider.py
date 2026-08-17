import pytest

from nl2sql.providers.rule_based import NoRuleMatchedError, RuleBasedProvider


@pytest.fixture
def provider():
    return RuleBasedProvider()


def _rows(demo_connection, sql):
    return demo_connection.execute(sql).fetchall()


def test_count_query(provider, demo_schema, demo_connection):
    sql = provider.generate("How many employees are there?", demo_schema)
    assert sql == "SELECT COUNT(*) FROM employees;"
    assert _rows(demo_connection, sql) == [(6,)]


def test_filter_by_related_table_name(provider, demo_schema, demo_connection):
    sql = provider.generate("List all employees in the Engineering department", demo_schema)
    assert "JOIN departments" in sql
    assert "departments.name = 'Engineering'" in sql
    rows = _rows(demo_connection, sql)
    assert len(rows) == 3


def test_average_aggregate(provider, demo_schema, demo_connection):
    sql = provider.generate("What is the average salary of employees?", demo_schema)
    assert sql == "SELECT AVG(salary) FROM employees;"
    assert _rows(demo_connection, sql)[0][0] == pytest.approx(120833.33, rel=1e-3)


def test_top_n_ranking(provider, demo_schema, demo_connection):
    sql = provider.generate("Show the top 3 highest paid employees", demo_schema)
    assert sql == "SELECT * FROM employees ORDER BY salary DESC LIMIT 3;"
    rows = _rows(demo_connection, sql)
    assert len(rows) == 3
    assert rows[0][1] == "Frank Nguyen"


def test_group_by_related_table(provider, demo_schema, demo_connection):
    sql = provider.generate("How many employees are in each department?", demo_schema)
    rows = dict((r[0], r[1]) for r in _rows(demo_connection, sql))
    assert rows == {"Engineering": 3, "Sales": 2, "Marketing": 1}


def test_date_comparator(provider, demo_schema, demo_connection):
    sql = provider.generate("List employees hired after 2022-01-01", demo_schema)
    assert "hire_date > '2022-01-01'" in sql
    rows = _rows(demo_connection, sql)
    assert len(rows) == 2


def test_sum_aggregate(provider, demo_schema, demo_connection):
    sql = provider.generate("What is the total budget of all projects?", demo_schema)
    assert sql == "SELECT SUM(budget) FROM projects;"
    assert _rows(demo_connection, sql)[0][0] == 520000.0


def test_plain_listing(provider, demo_schema, demo_connection):
    sql = provider.generate("Show all projects", demo_schema)
    assert sql == "SELECT * FROM projects;"
    assert len(_rows(demo_connection, sql)) == 4


def test_superlative_ranking_returns_full_row(provider, demo_schema, demo_connection):
    sql = provider.generate("Who is the lowest paid employee?", demo_schema)
    assert sql == "SELECT * FROM employees ORDER BY salary ASC LIMIT 1;"
    rows = _rows(demo_connection, sql)
    assert rows[0][1] == "David Lee"


def test_value_question_uses_aggregate_not_ranking(provider, demo_schema, demo_connection):
    sql = provider.generate("What is the highest budget project?", demo_schema)
    assert sql == "SELECT MAX(budget) FROM projects;"


def test_named_entity_equality_filter(provider, demo_schema, demo_connection):
    sql = provider.generate('List employees named "Alice Chen"', demo_schema)
    assert "name = 'Alice Chen'" in sql
    rows = _rows(demo_connection, sql)
    assert len(rows) == 1
    assert rows[0][1] == "Alice Chen"


def test_join_filter_without_explicit_in(provider, demo_schema, demo_connection):
    sql = provider.generate("How many projects does the Engineering department have?", demo_schema)
    assert "JOIN departments" in sql
    assert "departments.name = 'Engineering'" in sql
    assert _rows(demo_connection, sql) == [(2,)]


def test_sql_ends_with_semicolon(provider, demo_schema):
    sql = provider.generate("Show all projects", demo_schema)
    assert sql.endswith(";")


def test_raises_when_no_table_can_be_identified(provider, demo_schema):
    with pytest.raises(NoRuleMatchedError):
        provider.generate("What is the meaning of life?", demo_schema)


def test_custom_synonyms_extend_defaults(demo_schema, demo_connection):
    provider = RuleBasedProvider(extra_synonyms={"salary": ["comp"]})
    sql = provider.generate("What is the average comp of employees?", demo_schema)
    assert sql == "SELECT AVG(salary) FROM employees;"
