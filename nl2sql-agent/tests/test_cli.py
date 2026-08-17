import io
import contextlib

from nl2sql.cli import main


def _run(args):
    stdout = io.StringIO()
    with contextlib.redirect_stdout(stdout):
        exit_code = main(args)
    return exit_code, stdout.getvalue()


def test_cli_runs_against_demo_database_by_default():
    exit_code, output = _run(["How many employees are there?"])
    assert exit_code == 0
    assert "SELECT COUNT(*) FROM employees;" in output
    assert "COUNT(*)" in output


def test_cli_no_execute_flag_only_prints_sql():
    exit_code, output = _run(["--no-execute", "Show all projects"])
    assert exit_code == 0
    assert "SELECT * FROM projects;" in output
    assert "row" not in output


def test_cli_returns_nonzero_on_unrecognized_question():
    exit_code, output = _run(["What is the meaning of life?"])
    assert exit_code == 1


def test_cli_with_explicit_schema_file_and_no_execute():
    exit_code, output = _run(
        ["--schema", "examples/schema.json", "--no-execute", "Show all projects"]
    )
    assert exit_code == 0
    assert "SELECT * FROM projects;" in output
