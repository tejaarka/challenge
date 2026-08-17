import pytest

pytest.importorskip("openai", reason="openai is an optional extra; skip if not installed")

from nl2sql.providers.openai_provider import OpenAIProvider  # noqa: E402


class _FakeMessage:
    def __init__(self, content):
        self.content = content


class _FakeChoice:
    def __init__(self, content):
        self.message = _FakeMessage(content)


class _FakeResponse:
    def __init__(self, content):
        self.choices = [_FakeChoice(content)]


class _FakeCompletions:
    def __init__(self, content):
        self._content = content
        self.last_kwargs = None

    def create(self, **kwargs):
        self.last_kwargs = kwargs
        return _FakeResponse(self._content)


class _FakeChat:
    def __init__(self, content):
        self.completions = _FakeCompletions(content)


class _FakeClient:
    def __init__(self, content):
        self.chat = _FakeChat(content)


def test_raises_clear_error_without_api_key(demo_schema, monkeypatch):
    monkeypatch.delenv("OPENAI_API_KEY", raising=False)
    provider = OpenAIProvider()
    with pytest.raises(RuntimeError, match="OPENAI_API_KEY"):
        provider.generate("How many employees are there?", demo_schema)


def test_generate_returns_raw_model_output(demo_schema):
    fake_client = _FakeClient("```sql\nSELECT COUNT(*) FROM employees;\n```")
    provider = OpenAIProvider(client=fake_client)
    sql = provider.generate("How many employees are there?", demo_schema)
    assert "SELECT COUNT(*) FROM employees;" in sql


def test_generate_sends_schema_grounded_prompt(demo_schema):
    fake_client = _FakeClient("SELECT COUNT(*) FROM employees;")
    provider = OpenAIProvider(client=fake_client)
    provider.generate("How many employees are there?", demo_schema)

    messages = fake_client.chat.completions.last_kwargs["messages"]
    user_message = next(m["content"] for m in messages if m["role"] == "user")
    assert "employees" in user_message
    assert "How many employees are there?" in user_message
