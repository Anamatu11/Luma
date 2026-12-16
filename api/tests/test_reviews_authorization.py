"""Pruebas OIDC/JWT de extremo a extremo para el módulo Especialista — Sprint 3."""

import base64
import json
import time
import uuid
from types import SimpleNamespace

import jwt
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi.testclient import TestClient
from pydantic import SecretStr
from sqlalchemy import create_engine, select
from sqlalchemy.orm import Session
from sqlalchemy.pool import StaticPool

from app.core import auth
from app.core.config import Settings, get_settings
from app.db.base import Base
from app.db.models.review import ClinicalReview
from app.db.models.user import User, UserRole
from app.db.session import get_db
from app.main import app

ISSUER = "http://localhost:8080/realms/luma"
AUDIENCE = "luma-android"
PNG_BYTES = b"\x89PNG\r\n\x1a\nluma-oidc-review-test"


@pytest.fixture
def oidc_review_env(tmp_path, monkeypatch):
    engine = create_engine(
        "sqlite://",
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )
    Base.metadata.create_all(engine)

    promoter = User(
        id=uuid.uuid4(),
        oidc_issuer=ISSUER,
        oidc_subject="kc-sub-marcela-promoter",
        display_name="Marcela Promotora",
        role=UserRole.HEALTH_WORKER,
        health_facility="Puesto de salud El Tambo",
        is_active=True,
    )
    specialist_sofia = User(
        id=uuid.uuid4(),
        oidc_issuer=ISSUER,
        oidc_subject="kc-sub-sofia-specialist",
        display_name="Dra. Sofía Caicedo",
        role=UserRole.CLINICAL_REVIEWER,
        is_active=True,
    )
    specialist_second = User(
        id=uuid.uuid4(),
        oidc_issuer=ISSUER,
        oidc_subject="kc-sub-carlos-specialist",
        display_name="Dr. Carlos Dermatólogo",
        role=UserRole.CLINICAL_REVIEWER,
        is_active=True,
    )
    inactive_specialist = User(
        id=uuid.uuid4(),
        oidc_issuer=ISSUER,
        oidc_subject="kc-sub-inactive-specialist",
        display_name="Especialista Revocado",
        role=UserRole.CLINICAL_REVIEWER,
        is_active=False,
    )
    admin = User(
        id=uuid.uuid4(),
        oidc_issuer=ISSUER,
        oidc_subject="kc-sub-andres-admin",
        display_name="Andrés Admin",
        role=UserRole.ADMIN,
        is_active=True,
    )

    with Session(engine, expire_on_commit=False) as db:
        db.add_all(
            (promoter, specialist_sofia, specialist_second, inactive_specialist, admin)
        )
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

    encoded_key = base64.urlsafe_b64encode(b"s" * 32).decode()
    settings = Settings(
        _env_file=None,
        oidc_issuer_url=ISSUER,
        oidc_jwks_url=f"{ISSUER}/protocol/openid-connect/certs",
        oidc_audience=AUDIENCE,
        storage_encryption_key=SecretStr(encoded_key),
        storage_path=tmp_path,
    )

    def override_db():
        with Session(engine, expire_on_commit=False) as db:
            yield db

    app.dependency_overrides[get_db] = override_db
    app.dependency_overrides[get_settings] = lambda: settings
    with TestClient(app) as client:
        yield {
            "client": client,
            "engine": engine,
            "private_key": private_key,
            "promoter": promoter,
            "sofia": specialist_sofia,
            "second_specialist": specialist_second,
            "inactive_specialist": inactive_specialist,
            "admin": admin,
        }
    app.dependency_overrides.clear()
    engine.dispose()


def sign_jwt(private_key, subject: str, **claim_overrides) -> str:
    now = int(time.time())
    claims = {
        "iss": ISSUER,
        "sub": subject,
        "aud": AUDIENCE,
        "iat": now,
        "exp": now + 300,
    } | claim_overrides
    return jwt.encode(claims, private_key, algorithm="RS256", headers={"kid": "luma-kc-1"})


def bearer(token: str) -> dict[str, str]:
    return {"Authorization": f"Bearer {token}"}


def create_case_via_oidc(client: TestClient, promoter_token: str) -> str:
    case_id = str(uuid.uuid4())
    payload = {
        "id": case_id,
        "health_facility": "Puesto de salud El Tambo",
        "health_facility_code": "19256001",
        "body_zone": "LEFT_ARM",
        "evolution": "FROM_1_TO_6_MONTHS",
        "evolution_amount": 2,
        "evolution_unit": "MONTHS",
        "approx_age": 47,
        "approx_age_unit": "YEARS",
        "sex": "FEMALE",
        "consent_analysis": True,
        "consent_research": True,
        "consent_method": "VERBAL_WITH_WITNESS",
        "witness_name": "Testigo Vereda",
        "consent_text_version": "v4",
        "consent_recorded_at": "2026-12-09T11:00:00Z",
        "predicted_class": "MALIGNANT",
        "score_malignant": 0.78,
        "score_benign": 0.14,
        "score_non_neoplastic": 0.08,
        "model_version": "model_b_v1.3",
        "captured_at": "2026-12-09T11:02:00Z",
    }
    resp = client.post(
        "/api/v1/cases",
        headers=bearer(promoter_token),
        data={"case_json": json.dumps(payload)},
        files={"image_file": ("lesion.png", PNG_BYTES, "image/png")},
    )
    assert resp.status_code == 201, resp.text
    return case_id


def test_review_endpoints_return_401_without_valid_oidc_token(oidc_review_env):
    client = oidc_review_env["client"]
    private_key = oidc_review_env["private_key"]
    sofia = oidc_review_env["sofia"]
    sample_id = uuid.uuid4()

    # 1. Sin header Authorization
    assert client.get("/api/v1/reviews/queue").status_code == 401
    assert client.get(f"/api/v1/reviews/cases/{sample_id}").status_code == 401
    assert (
        client.post(
            f"/api/v1/reviews/cases/{sample_id}",
            json={"final_label": "MALIGNANT", "fitzpatrick_group": "V_VI", "suggested_action": "PRIORITY_MEDICAL_EVALUATION"},
        ).status_code
        == 401
    )
    assert client.get("/api/v1/reviews/history").status_code == 401

    # 2. Token expirado
    expired = sign_jwt(private_key, sofia.oidc_subject, exp=int(time.time()) - 30)
    assert client.get("/api/v1/reviews/queue", headers=bearer(expired)).status_code == 401

    # 3. Token firmado con otra llave privada (atacante externo)
    attacker_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    forged = sign_jwt(attacker_key, sofia.oidc_subject)
    assert client.get("/api/v1/reviews/queue", headers=bearer(forged)).status_code == 401

    # 4. Audiencia o issuer incorrectos
    bad_aud = sign_jwt(private_key, sofia.oidc_subject, aud="otro-cliente")
    assert client.get("/api/v1/reviews/queue", headers=bearer(bad_aud)).status_code == 401


def test_promoter_admin_inactive_and_unprovisioned_oidc_tokens_receive_403(oidc_review_env):
    client = oidc_review_env["client"]
    private_key = oidc_review_env["private_key"]
    promoter = oidc_review_env["promoter"]
    admin = oidc_review_env["admin"]
    inactive = oidc_review_env["inactive_specialist"]

    promoter_token = sign_jwt(
        private_key,
        promoter.oidc_subject,
        # Incluso si el JWT externo trajera un claim role adulterado, LUMA usa su BD interna
        role="CLINICAL_REVIEWER",
    )
    case_id = create_case_via_oidc(client, promoter_token)

    forbidden_tokens = [
        promoter_token,
        sign_jwt(private_key, admin.oidc_subject),
        sign_jwt(private_key, inactive.oidc_subject),
        sign_jwt(private_key, "kc-sub-usuario-no-registrado-en-luma"),
    ]
    for token in forbidden_tokens:
        assert client.get("/api/v1/reviews/queue", headers=bearer(token)).status_code == 403
        assert (
            client.get(f"/api/v1/reviews/cases/{case_id}", headers=bearer(token)).status_code
            == 403
        )
        assert (
            client.post(
                f"/api/v1/reviews/cases/{case_id}",
                headers=bearer(token),
                json={"final_label": "MALIGNANT", "fitzpatrick_group": "V_VI", "suggested_action": "PRIORITY_MEDICAL_EVALUATION"},
            ).status_code
            == 403
        )
        assert client.get("/api/v1/reviews/history", headers=bearer(token)).status_code == 403


def test_oidc_maps_issuer_and_subject_to_internal_reviewer_uuid_and_returns_409_on_double_review(
    oidc_review_env,
):
    client = oidc_review_env["client"]
    engine = oidc_review_env["engine"]
    private_key = oidc_review_env["private_key"]
    promoter = oidc_review_env["promoter"]
    sofia = oidc_review_env["sofia"]
    second_specialist = oidc_review_env["second_specialist"]

    promoter_token = sign_jwt(private_key, promoter.oidc_subject)
    sofia_token = sign_jwt(private_key, sofia.oidc_subject)
    second_token = sign_jwt(private_key, second_specialist.oidc_subject)

    case_id = create_case_via_oidc(client, promoter_token)

    # La Especialista autenticada puede descargar la imagen clínica y registrar su revisión
    img_resp = client.get(f"/api/v1/cases/{case_id}/image", headers=bearer(sofia_token))
    assert img_resp.status_code == 200
    assert img_resp.content == PNG_BYTES

    create_resp = client.post(
        f"/api/v1/reviews/cases/{case_id}",
        headers=bearer(sofia_token),
        json={
            "final_label": "MALIGNANT",
            "fitzpatrick_group": "V_VI", "suggested_action": "PRIORITY_MEDICAL_EVALUATION",
            "comment": "Confirmado; remitir prioritariamente.",
            "candidate_for_training": True,
        },
    )
    assert create_resp.status_code == 201, create_resp.text
    body = create_resp.json()
    assert body["reviewer_user_id"] == str(sofia.id)
    assert body["reviewer_user_id"] != sofia.oidc_subject
    assert body["outcome"] == "CONFIRMED"

    with Session(engine) as db:
        persisted = db.scalar(
            select(ClinicalReview).where(ClinicalReview.case_id == uuid.UUID(case_id))
        )
        assert persisted is not None
        assert persisted.reviewer_user_id == sofia.id

    # Si un segundo Especialista intenta revisar el mismo caso, recibe 409 Conflict
    second_attempt = client.post(
        f"/api/v1/reviews/cases/{case_id}",
        headers=bearer(second_token),
        json={
            "final_label": "BENIGN",
            "fitzpatrick_group": "V_VI", "suggested_action": "PRIORITY_MEDICAL_EVALUATION",
            "candidate_for_training": False,
        },
    )
    assert second_attempt.status_code == 409