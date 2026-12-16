import base64
import hashlib
import json
import uuid

import pytest
from pydantic import SecretStr
from fastapi.testclient import TestClient
from sqlalchemy import create_engine, func, select
from sqlalchemy.orm import Session
from sqlalchemy.pool import StaticPool

from app.core.auth import get_current_user
from app.core.config import Settings, get_settings
from app.core.storage import EncryptedLocalStorage
from app.db.base import Base
from app.db.models.case import Case
from app.db.models.consent import ConsentEvidence
from app.db.models.user import User, UserRole
from app.db.session import get_db
from app.main import app
from app.schemas.case import CaseCreate
from app.services.case_service import request_fingerprint

PNG_BYTES = b"\x89PNG\r\n\x1a\nluma-test-image"


def make_user(role: UserRole = UserRole.HEALTH_WORKER) -> User:
    return User(
        id=uuid.uuid4(),
        oidc_issuer="https://issuer.example/realms/luma",
        oidc_subject=str(uuid.uuid4()),
        display_name="Test user",
        role=role,
        health_facility="Puesto de salud de prueba" if role == UserRole.HEALTH_WORKER else None,
    )


@pytest.fixture
def api_context(tmp_path):
    engine = create_engine(
        "sqlite://",
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )
    Base.metadata.create_all(engine)
    with Session(engine, expire_on_commit=False) as db:
        user = make_user()
        db.add(user)
        db.commit()

    encoded_key = base64.urlsafe_b64encode(b"k" * 32).decode()
    settings = Settings(
        _env_file=None,
        storage_encryption_key=SecretStr(encoded_key),
        storage_path=tmp_path,
    )

    def override_db():
        with Session(engine, expire_on_commit=False) as db:
            yield db

    app.dependency_overrides[get_db] = override_db
    app.dependency_overrides[get_current_user] = lambda: user
    app.dependency_overrides[get_settings] = lambda: settings
    with TestClient(app) as client:
        yield client, engine, user, settings
    app.dependency_overrides.clear()
    engine.dispose()


def make_payload(**overrides) -> dict:
    return {
        "id": str(uuid.uuid4()),
        "health_facility": "Puesto de salud El Tambo",
        "health_facility_code": "190010001",
        "body_zone": "LEFT_ARM",
        "evolution": "FROM_1_TO_6_MONTHS",
        "evolution_amount": 4,
        "evolution_unit": "MONTHS",
        "approx_age": 58,
        "approx_age_unit": "MONTHS",
        "sex": "FEMALE",
        "consent_analysis": True,
        "consent_research": False,
        "consent_method": "SIGNATURE",
        "consent_text_version": "v4",
        "consent_recorded_at": "2026-12-08T10:00:00Z",
        "predicted_class": None,
        "score_malignant": 0.4,
        "score_benign": 0.35,
        "score_non_neoplastic": 0.25,
        "model_version": "model-a-1",
        "captured_at": "2026-12-08T10:05:00Z",
    } | overrides


def multipart(payload: dict, include_image: bool = True):
    files = {
        "case_json": (None, json.dumps(payload)),
        "signature_file": ("signature.png", PNG_BYTES, "image/png"),
    }
    if include_image:
        files["image_file"] = ("lesion.png", PNG_BYTES, "image/png")
    return files


def test_post_is_idempotent_and_preserves_intake_metadata(api_context):
    client, engine, user, settings = api_context
    payload = make_payload()

    created = client.post("/api/v1/cases", files=multipart(payload))
    repeated = client.post("/api/v1/cases", files=multipart(payload))

    assert created.status_code == 201
    assert repeated.status_code == 200
    assert created.json()["id"] == repeated.json()["id"] == payload["id"]
    assert created.json()["image_available"] is True

    with Session(engine) as db:
        case = db.get(Case, uuid.UUID(payload["id"]))
        evidence = db.get(ConsentEvidence, uuid.UUID(payload["id"]))
        assert case.created_by_user_id == user.id
        assert case.health_facility_code == "190010001"
        assert (case.approx_age, case.approx_age_unit.value) == (58, "MONTHS")
        assert (case.evolution_amount, case.evolution_unit.value) == (4, "MONTHS")
        assert case.image_object_key is not None
        assert evidence.signature_object_key is not None
        assert db.scalar(select(func.count()).select_from(Case)) == 1

    listed = client.get("/api/v1/cases/mine")
    assert listed.status_code == 200
    assert listed.json()[0]["approx_age_unit"] == "MONTHS"
    assert listed.json()[0]["health_facility_code"] == "190010001"
    assert listed.json()[0]["image_available"] is True

    image = client.get(f"/api/v1/cases/{payload['id']}/image")
    assert image.status_code == 200
    assert image.content == PNG_BYTES
    assert image.headers["cache-control"] == "no-store"
    assert b"luma-test-image" not in (
        settings.storage_path / case.image_object_key
    ).read_bytes()


def test_current_user_returns_server_authorized_identity(api_context):
    client, _, user, _ = api_context

    response = client.get("/api/v1/auth/me")

    assert response.status_code == 200
    assert response.json() == {
        "id": str(user.id),
        "display_name": user.display_name,
        "role": user.role.value,
    }


def test_post_rejects_reuse_of_case_id_with_different_payload(api_context):
    client, _, _, _ = api_context
    payload = make_payload()
    assert client.post("/api/v1/cases", files=multipart(payload)).status_code == 201

    changed = payload | {"health_facility": "Otra sede"}
    response = client.post("/api/v1/cases", files=multipart(changed))

    assert response.status_code == 409


def test_post_requires_signature_and_valid_age_units(api_context):
    client, engine, _, _ = api_context
    payload = make_payload()
    response = client.post(
        "/api/v1/cases",
        files={"case_json": (None, json.dumps(payload))},
    )
    assert response.status_code == 422

    invalid_age = make_payload(approx_age=111, approx_age_unit="YEARS")
    response = client.post(
        "/api/v1/cases",
        files=multipart(invalid_age, include_image=False),
    )
    assert response.status_code == 422
    with Session(engine) as db:
        assert db.scalar(select(func.count()).select_from(Case)) == 0


def test_my_cases_and_image_are_scoped_to_the_owner(api_context):
    client, engine, owner, settings = api_context
    payload = make_payload()
    assert client.post("/api/v1/cases", files=multipart(payload)).status_code == 201

    other_user = make_user()
    with Session(engine, expire_on_commit=False) as db:
        db.add(other_user)
        db.commit()

    reviewer = make_user(UserRole.CLINICAL_REVIEWER)
    with Session(engine, expire_on_commit=False) as db:
        db.add(reviewer)
        db.commit()
    app.dependency_overrides[get_current_user] = lambda: reviewer
    reviewer_image = client.get(f"/api/v1/cases/{payload['id']}/image")
    assert reviewer_image.status_code == 200
    assert reviewer_image.content == PNG_BYTES
    assert client.get("/api/v1/cases/mine").status_code == 403

    app.dependency_overrides[get_current_user] = lambda: other_user
    assert client.get("/api/v1/cases/mine").json() == []
    image_response = client.get(f"/api/v1/cases/{payload['id']}/image")
    assert image_response.status_code == 404

    admin = make_user(UserRole.ADMIN)
    app.dependency_overrides[get_current_user] = lambda: admin
    assert client.get(f"/api/v1/cases/{payload['id']}/image").status_code == 403

    app.dependency_overrides[get_current_user] = lambda: owner
    image_key = None
    with Session(engine) as db:
        image_key = db.get(Case, uuid.UUID(payload["id"])).image_object_key
    assert image_key is not None
    assert EncryptedLocalStorage.from_settings(settings).get(image_key) == PNG_BYTES


def test_post_requires_a_promoter_role(api_context):
    client, _, _, _ = api_context
    reviewer = make_user(UserRole.CLINICAL_REVIEWER)
    app.dependency_overrides[get_current_user] = lambda: reviewer

    response = client.post("/api/v1/cases", files=multipart(make_payload()))

    assert response.status_code == 403


def test_v5_consent_requires_signer_matching_age(api_context):
    client, engine, _, _ = api_context
    # make_payload: 58 meses (menor de edad).
    missing = make_payload(consent_text_version="v5")
    assert client.post("/api/v1/cases", files=multipart(missing)).status_code == 422

    minor_self_signed = make_payload(consent_text_version="v5", consent_signer="SELF")
    assert client.post("/api/v1/cases", files=multipart(minor_self_signed)).status_code == 422

    adult_by_representative = make_payload(
        consent_text_version="v5",
        consent_signer="LEGAL_REPRESENTATIVE",
        approx_age=40,
        approx_age_unit="YEARS",
    )
    assert client.post("/api/v1/cases", files=multipart(adult_by_representative)).status_code == 422

    minor = make_payload(consent_text_version="v5", consent_signer="LEGAL_REPRESENTATIVE")
    adult = make_payload(
        consent_text_version="v5", consent_signer="SELF", approx_age=40, approx_age_unit="YEARS",
    )
    assert client.post("/api/v1/cases", files=multipart(minor)).status_code == 201
    assert client.post("/api/v1/cases", files=multipart(adult)).status_code == 201

    with Session(engine) as db:
        assert db.get(Case, uuid.UUID(minor["id"])).consent_signer.value == "LEGAL_REPRESENTATIVE"
        assert db.get(Case, uuid.UUID(adult["id"])).consent_signer.value == "SELF"
        assert db.scalar(select(func.count()).select_from(Case)) == 2


def test_legacy_case_fingerprint_ignores_missing_signer():
    """Un caso v4 reenviado tras el despliegue conserva su huella de idempotencia."""
    payload = CaseCreate.model_validate(make_payload())
    legacy_json = json.dumps(
        {k: v for k, v in payload.model_dump(mode="json").items() if k != "consent_signer"},
        sort_keys=True,
        separators=(",", ":"),
    ).encode("utf-8")
    expected = hashlib.sha256(legacy_json)
    for label in (b"image", b"signature"):
        expected.update(b"\0" + label + b"\0")
    assert request_fingerprint(payload, None, None) == expected.hexdigest()
