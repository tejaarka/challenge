from nl2sql.schema import Schema


def test_from_sqlite_introspects_tables_and_columns(demo_schema):
    assert set(demo_schema.table_names()) == {"departments", "employees", "projects"}

    employees = demo_schema.get_table("employees")
    assert employees is not None
    assert employees.has_column("salary")
    assert employees.has_column("department_id")
    assert not employees.has_column("nonexistent")


def test_from_sqlite_introspects_foreign_keys(demo_schema):
    employees = demo_schema.get_table("employees")
    assert len(employees.foreign_keys) == 1
    fk = employees.foreign_keys[0]
    assert fk.column == "department_id"
    assert fk.references_table == "departments"
    assert fk.references_column == "id"


def test_find_foreign_key_to(demo_schema):
    fk = demo_schema.find_foreign_key_to("employees", "departments")
    assert fk is not None
    assert fk.references_table == "departments"

    assert demo_schema.find_foreign_key_to("departments", "employees") is None


def test_to_ddl_contains_table_and_column_names(demo_schema):
    ddl = demo_schema.to_ddl()
    assert "CREATE TABLE employees" in ddl
    assert "salary" in ddl
    assert "FOREIGN KEY (department_id) REFERENCES departments(id)" in ddl


def test_from_dict_round_trip():
    data = {
        "tables": [
            {
                "name": "widgets",
                "columns": [
                    {"name": "id", "type": "INTEGER", "primary_key": True},
                    {"name": "label", "type": "TEXT"},
                ],
            }
        ]
    }
    schema = Schema.from_dict(data)
    assert schema.has_table("widgets")
    assert schema.get_table("widgets").has_column("label")


def test_from_json(tmp_path):
    import json

    schema_path = tmp_path / "schema.json"
    schema_path.write_text(
        json.dumps(
            {
                "tables": [
                    {
                        "name": "things",
                        "columns": [{"name": "id", "type": "INTEGER", "primary_key": True}],
                    }
                ]
            }
        )
    )
    schema = Schema.from_json(str(schema_path))
    assert schema.has_table("things")
