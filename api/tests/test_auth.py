import time
import uuid
from types import SimpleNamespace

import jwt
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi import HTTPException
from fastapi.security import HTTPAuthorizationCredentials
from sqlalchemy import create_engine
from sqlalchemy.orm import Session

from app.core import auth
from app.core.config import Settings
from app.db.base import Base
from app.db.models.user import User, UserRole

ISSUER = "https://issuer.example/realms/luma"
AUDIENCE = "luma-android"


@pytest.fixture
def auth_context(monkeypatch):
    engine = create_engine("sqlite://")
    Base.metadata.create_all(engine)
    db = Session(engine)
    user = User(
        id=uuid.uuid4(),
        oidc_issuer=ISSUER,
        oidc_subject="known-subject",
        display_name="Test user",
        role=UserRole.HEALTH_WORKER,
        is_active=True,
    )
    db.add(user)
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
    )
    yield db, user, private_key, settings
    db.close()
    engine.dispose()


def token_for(private_key, **overrides) -> str:
    claims = {
        "iss": ISSUER,
        "sub": "known-subject",
        "aud": AUDIENCE,
        "iat": int(time.time()),
        "exp": int(time.time()) + 60,
        "role": "ADMIN",
    } | overrides
    return jwt.encode(claims, private_key, algorithm="RS256", headers={"kid": "test-key"})


def credentials(token: str) -> HTTPAuthorizationCredentials:
    return HTTPAuthorizationCredentials(scheme="Bearer", credentials=token)


def test_valid_jwt_resolves_role_from_luma_database(auth_context):
    db, expected_user, private_key, settings = auth_context

    user = auth.get_current_user(
        credentials=credentials(token_for(private_key)),
        db=db,
        settings=settings,
    )

    assert user.id == expected_user.id
    assert user.role == UserRole.HEALTH_WORKER


def test_invalid_audience_is_unauthorized(auth_context):
    db, _, private_key, settings = auth_context

    with pytest.raises(HTTPException) as error:
        auth.get_current_user(
            credentials=credentials(token_for(private_key, aud="another-client")),
            db=db,
            settings=settings,
        )

    assert error.value.status_code == 401


def test_unknown_oidc_subject_is_forbidden(auth_context):
    db, _, private_key, settings = auth_context

    with pytest.raises(HTTPException) as error:
        auth.get_current_user(
            credentials=credentials(token_for(private_key, sub="unprovisioned-subject")),
            db=db,
            settings=settings,
        )

    assert error.value.status_code == 403


def test_missing_credentials_and_unconfigured_oidc_fail_closed(auth_context):
    db, _, _, settings = auth_context

    with pytest.raises(HTTPException) as no_token:
        auth.get_current_user(credentials=None, db=db, settings=settings)
    assert no_token.value.status_code == 401

    unconfigured = Settings(_env_file=None)
    with pytest.raises(HTTPException) as no_config:
        auth.get_current_user(
            credentials=credentials("not-a-token"),
            db=db,
            settings=unconfigured,
        )
    assert no_config.value.status_code == 503
