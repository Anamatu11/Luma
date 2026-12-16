"""Gestión de usuarios del Administrador (`/api/v1/admin/users`)."""

import base64
import time
import uuid
from types import SimpleNamespace

import jwt
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi.testclient import TestClient
from pydantic import SecretStr
from sqlalchemy import create_engine
from sqlalchemy.orm import Session
from sqlalchemy.pool import StaticPool

from app.core import auth
from app.core.config import Settings, get_settings
from app.db.base import Base
from app.db.models.user import User, UserRole
from app.db.session import get_db
from app.main import app

ISSUER = "http://localhost:8080/realms/luma"
AUDIENCE = "luma-android"


@pytest.fixture
def env(tmp_path, monkeypatch):
    engine = create_engine(
        "sqlite://",
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )
    Base.metadata.create_all(engine)
    users = {
        "admin": User(
            id=uuid.uuid4(), oidc_issuer=ISSUER, oidc_subject="kc-admin",
            display_name="Andrés Admin", role=UserRole.ADMIN, is_active=True,
        ),
        "promoter": User(
            id=uuid.uuid4(), oidc_issuer=ISSUER, oidc_subject="kc-promoter",
            display_name="Marcela Promotora", role=UserRole.HEALTH_WORKER,
            health_facility="Puesto de salud El Tambo", is_active=True,
        ),
        "specialist": User(
            id=uuid.uuid4(), oidc_issuer=ISSUER, oidc_subject="kc-specialist",
            display_name="Dra. Sofía Caicedo", role=UserRole.CLINICAL_REVIEWER, is_active=True,
        ),
    }
    with Session(engine, expire_on_commit=False) as db:
        db.add_all(users.values())
        db.commit()

    private_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    public_key = private_key.public_key()
    monkeypatch.setattr(
        auth,
        "_jwks_client",
        lambda _url: SimpleNamespace(
            get_signing_key_from_jwt=lambda _token: SimpleNamespace(key=public_key),
        ),
    )
    settings = Settings(
        _env_file=None,
        oidc_issuer_url=ISSUER,
        oidc_jwks_url=f"{ISSUER}/protocol/openid-connect/certs",
        oidc_audience=AUDIENCE,
        storage_encryption_key=SecretStr(base64.urlsafe_b64encode(b"s" * 32).decode()),
        storage_path=tmp_path,
    )

    def override_db():
        with Session(engine, expire_on_commit=False) as db:
            yield db

    app.dependency_overrides[get_db] = override_db
    app.dependency_overrides[get_settings] = lambda: settings
    with TestClient(app) as client:
        yield SimpleNamespace(client=client, key=private_key, users=users)
    app.dependency_overrides.clear()
    engine.dispose()


def headers(env, who: str) -> dict[str, str]:
    now = int(time.time())
    token = jwt.encode(
        {"iss": ISSUER, "sub": env.users[who].oidc_subject, "aud": AUDIENCE, "iat": now, "exp": now + 300},
        env.key,
        algorithm="RS256",
        headers={"kid": "test"},
    )
    return {"Authorization": f"Bearer {token}"}


def test_only_admin_can_list_users(env):
    assert env.client.get("/api/v1/admin/users").status_code == 401
    assert env.client.get("/api/v1/admin/users", headers=headers(env, "promoter")).status_code == 403
    assert env.client.get("/api/v1/admin/users", headers=headers(env, "specialist")).status_code == 403

    response = env.client.get("/api/v1/admin/users", headers=headers(env, "admin"))

    assert response.status_code == 200
    body = response.json()
    assert [user["role"] for user in body] == ["ADMIN", "CLINICAL_REVIEWER", "HEALTH_WORKER"]
    assert all("oidc_subject" not in user and "oidc_issuer" not in user for user in body)


def test_admin_deactivates_a_user_and_the_user_loses_access(env):
    promoter_id = str(env.users["promoter"].id)

    response = env.client.patch(
        f"/api/v1/admin/users/{promoter_id}",
        json={"is_active": False},
        headers=headers(env, "admin"),
    )

    assert response.status_code == 200
    assert response.json()["is_active"] is False
    assert env.client.get("/api/v1/auth/me", headers=headers(env, "promoter")).status_code == 403


def test_changing_role_away_from_promoter_clears_the_facility(env):
    response = env.client.patch(
        f"/api/v1/admin/users/{env.users['promoter'].id}",
        json={"role": "CLINICAL_REVIEWER"},
        headers=headers(env, "admin"),
    )

    assert response.status_code == 200
    assert response.json()["role"] == "CLINICAL_REVIEWER"
    assert response.json()["health_facility"] is None


def test_promoter_requires_a_health_facility(env):
    response = env.client.patch(
        f"/api/v1/admin/users/{env.users['specialist'].id}",
        json={"role": "HEALTH_WORKER"},
        headers=headers(env, "admin"),
    )
    assert response.status_code == 422

    response = env.client.patch(
        f"/api/v1/admin/users/{env.users['specialist'].id}",
        json={"role": "HEALTH_WORKER", "health_facility": "  Puesto de salud Jambaló  "},
        headers=headers(env, "admin"),
    )
    assert response.status_code == 200
    assert response.json()["health_facility"] == "Puesto de salud Jambaló"


def test_admin_cannot_lock_themselves_out(env):
    admin_id = env.users["admin"].id
    for change in ({"is_active": False}, {"role": "CLINICAL_REVIEWER"}):
        response = env.client.patch(
            f"/api/v1/admin/users/{admin_id}", json=change, headers=headers(env, "admin"),
        )
        assert response.status_code == 409


def test_unknown_fields_and_users_are_rejected(env):
    response = env.client.patch(
        f"/api/v1/admin/users/{env.users['promoter'].id}",
        json={"oidc_subject": "otro"},
        headers=headers(env, "admin"),
    )
    assert response.status_code == 422

    response = env.client.patch(
        f"/api/v1/admin/users/{uuid.uuid4()}", json={"is_active": False}, headers=headers(env, "admin"),
    )
    assert response.status_code == 404
