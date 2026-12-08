from fastapi.testclient import TestClient

from app import main
from app.main import app

client = TestClient(app)


def test_health():
    assert client.get("/health").json() == {"status": "ok"}


def test_case_routes_require_authentication():
    response = client.get("/api/v1/cases/mine")

    assert response.status_code == 401
    assert response.headers["www-authenticate"] == "Bearer"


def test_current_user_route_requires_authentication():
    response = client.get("/api/v1/auth/me")

    assert response.status_code == 401
    assert response.headers["www-authenticate"] == "Bearer"


def test_health_db_ok(monkeypatch):
    monkeypatch.setattr(main, "check_database", lambda: None)
    response = client.get("/health/db")
    assert response.status_code == 200
    assert response.json() == {"database": "ok"}


def test_health_db_unavailable_hides_details(monkeypatch, caplog):
    def fail():
        raise RuntimeError("postgresql://usuario:secreto@host/db")

    monkeypatch.setattr(main, "check_database", fail)
    response = client.get("/health/db")
    assert response.status_code == 503
    assert response.json() == {"database": "unavailable"}
    assert "secreto" not in response.text
    assert "secreto" not in caplog.text
