"""Pruebas integradas cruzadas (Promotor -> Especialista -> Administrador) — Sprint 5."""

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
PNG_BYTES = b"\x89PNG\r\n\x1a\nluma-sprint5-cross-role"


@pytest.fixture
def cross_role_env(tmp_path, monkeypatch):
    engine = create_engine(
        "sqlite://",
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )
    Base.metadata.create_all(engine)

    promoter = User(
        id=uuid.uuid4(),
        oidc_issuer=ISSUER,
        oidc_subject="kc-marcela-s5",
        display_name="Marcela Promotora",
        role=UserRole.HEALTH_WORKER,
        health_facility="Puesto de salud El Tambo",
        is_active=True,
    )
    specialist = User(
        id=uuid.uuid4(),
        oidc_issuer=ISSUER,
        oidc_subject="kc-sofia-s5",
        display_name="Dra. Sofía Caicedo",
        role=UserRole.CLINICAL_REVIEWER,
        is_active=True,
    )
    admin = User(
        id=uuid.uuid4(),
        oidc_issuer=ISSUER,
        oidc_subject="kc-andres-s5",
        display_name="Andrés Admin",
        role=UserRole.ADMIN,
        is_active=True,
    )
    with Session(engine, expire_on_commit=False) as db:
        db.add_all((promoter, specialist, admin))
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

    encoded_key = base64.urlsafe_b64encode(b"z" * 32).decode()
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
            "private_key": private_key,
            "promoter": promoter,
            "specialist": specialist,
            "admin": admin,
        }
    app.dependency_overrides.clear()
    engine.dispose()


def _token_for(private_key, user: User) -> dict[str, str]:
    now = int(time.time())
    encoded = jwt.encode(
        {
            "iss": ISSUER,
            "sub": user.oidc_subject,
            "aud": AUDIENCE,
            "iat": now,
            "exp": now + 300,
        },
        private_key,
        algorithm="RS256",
        headers={"kid": "luma-s5"},
    )
    return {"Authorization": f"Bearer {encoded}"}


def _build_case_payload(
    *,
    health_facility: str,
    health_facility_code: str,
    predicted_class: str | None,
    score_malignant: float,
    consent_research: bool,
) -> dict:
    remaining = round(max(0.0, 1.0 - score_malignant), 4)
    return {
        "id": str(uuid.uuid4()),
        "health_facility": health_facility,
        "health_facility_code": health_facility_code,
        "body_zone": "LEFT_ARM",
        "evolution": "FROM_1_TO_6_MONTHS",
        "evolution_amount": 3,
        "evolution_unit": "MONTHS",
        "approx_age": 46,
        "approx_age_unit": "YEARS",
        "sex": "FEMALE",
        "consent_analysis": True,
        "consent_research": consent_research,
        "consent_method": "VERBAL_WITH_WITNESS",
        "witness_name": "Testigo Reservado S5",
        "consent_text_version": "v4",
        "consent_recorded_at": "2026-12-09T09:00:00Z",
        "predicted_class": predicted_class,
        "score_malignant": score_malignant,
        "score_benign": round(remaining * 0.6, 4),
        "score_non_neoplastic": round(remaining - round(remaining * 0.6, 4), 4),
        "model_version": "model_b_v1.3",
        "captured_at": "2026-12-09T09:05:00Z",
    }


def test_sprint5_end_to_end_sync_review_and_admin_facility_consistency(cross_role_env):
    client = cross_role_env["client"]
    private_key = cross_role_env["private_key"]
    promoter_headers = _token_for(private_key, cross_role_env["promoter"])
    specialist_headers = _token_for(private_key, cross_role_env["specialist"])
    admin_headers = _token_for(private_key, cross_role_env["admin"])

    # 1. Promotor sincroniza 3 casos capturados offline (El Tambo: 2, Timbío: 1), con reintento idempotente
    case_el_tambo_1 = _build_case_payload(
        health_facility="Puesto de salud El Tambo",
        health_facility_code="19256001",
        predicted_class="MALIGNANT",
        score_malignant=0.84,
        consent_research=True,
    )
    case_el_tambo_2 = _build_case_payload(
        health_facility="Puesto de salud El Tambo",
        health_facility_code="19256001",
        predicted_class=None,
        score_malignant=0.41,
        consent_research=False,
    )
    case_timbio = _build_case_payload(
        health_facility="Hospital Timbío",
        health_facility_code="19807001",
        predicted_class="BENIGN",
        score_malignant=0.11,
        consent_research=True,
    )

    for payload in (case_el_tambo_1, case_el_tambo_2, case_timbio):
        r1 = client.post(
            "/api/v1/cases",
            headers=promoter_headers,
            data={"case_json": json.dumps(payload)},
            files={"image_file": ("lesion.png", PNG_BYTES, "image/png")},
        )
        assert r1.status_code == 201, r1.text

    # Reintento por red inestable del caso 1 -> 200 idempotente, cero duplicados
    retry = client.post(
        "/api/v1/cases",
        headers=promoter_headers,
        data={"case_json": json.dumps(case_el_tambo_1)},
        files={"image_file": ("lesion.png", PNG_BYTES, "image/png")},
    )
    assert retry.status_code == 200

    # 2. Especialista ve los 3 casos ordenados por prioridad, descarga imagen y revisa 2 de ellos
    queue = client.get("/api/v1/reviews/queue", headers=specialist_headers).json()
    assert [item["id"] for item in queue] == [
        case_el_tambo_1["id"],
        case_el_tambo_2["id"],
        case_timbio["id"],
    ]

    img = client.get(f"/api/v1/cases/{case_el_tambo_1['id']}/image", headers=specialist_headers)
    assert img.status_code == 200
    assert img.content == PNG_BYTES

    rev1 = client.post(
        f"/api/v1/reviews/cases/{case_el_tambo_1['id']}",
        headers=specialist_headers,
        json={
            "final_label": "MALIGNANT",
            "fitzpatrick_group": "V_VI", "suggested_action": "PRIORITY_MEDICAL_EVALUATION",
            "candidate_for_training": True,
        },
    )
    assert rev1.status_code == 201
    assert rev1.json()["outcome"] == "CONFIRMED"

    rev2 = client.post(
        f"/api/v1/reviews/cases/{case_el_tambo_2['id']}",
        headers=specialist_headers,
        json={
            "final_label": "BENIGN",
            "fitzpatrick_group": "III_IV", "suggested_action": "PRIORITY_MEDICAL_EVALUATION",
            "candidate_for_training": False,
        },
    )
    assert rev2.status_code == 201
    assert rev2.json()["outcome"] == "CORRECTED"

    # 3. Promotor ve estados actualizados en F1.7 (2 REVIEWED, 1 SUBMITTED) y foto eliminada en el caso sin consent_research
    my_cases = {item["id"]: item for item in client.get("/api/v1/cases/mine", headers=promoter_headers).json()}
    assert len(my_cases) == 3
    assert my_cases[case_el_tambo_1["id"]]["status"] == "REVIEWED"
    assert my_cases[case_el_tambo_1["id"]]["image_available"] is True
    assert my_cases[case_el_tambo_2["id"]]["status"] == "REVIEWED"
    assert my_cases[case_el_tambo_2["id"]]["image_available"] is False
    assert my_cases[case_timbio["id"]]["status"] == "SUBMITTED"

    # 4. Administrador (Sprint 5A) consulta conteos agregados consistentes con F2; Promotor/Especialista reciben 403
    assert client.get("/api/v1/reviews/facility-summary", headers=promoter_headers).status_code == 403
    assert client.get("/api/v1/reviews/facility-summary", headers=specialist_headers).status_code == 403

    summary_resp = client.get("/api/v1/reviews/facility-summary", headers=admin_headers)
    assert summary_resp.status_code == 200
    by_facility = {row["health_facility"]: row for row in summary_resp.json()}

    assert by_facility["Hospital Timbío"] == {
        "health_facility": "Hospital Timbío",
        "health_facility_code": "19807001",
        "received_count": 1,
        "pending_review_count": 1,
        "reviewed_count": 0,
        "confirmed_count": 0,
        "corrected_count": 0,
        "unique_people_label": "No disponible",
    }
    assert by_facility["Puesto de salud El Tambo"] == {
        "health_facility": "Puesto de salud El Tambo",
        "health_facility_code": "19256001",
        "received_count": 2,
        "pending_review_count": 0,
        "reviewed_count": 2,
        "confirmed_count": 1,
        "corrected_count": 1,
        "unique_people_label": "No disponible",
    }
