import base64
import json
import uuid

import pytest
from fastapi.testclient import TestClient
from pydantic import SecretStr
from sqlalchemy import create_engine
from sqlalchemy.orm import Session
from sqlalchemy.pool import StaticPool

from app.core.auth import get_current_user
from app.core.config import Settings, get_settings
from app.db.base import Base
from app.db.models.user import User, UserRole
from app.db.session import get_db
from app.main import app

PNG_BYTES = b"\x89PNG\r\n\x1a\nluma-review-test-image"


def make_user(role: UserRole, name: str) -> User:
    return User(
        id=uuid.uuid4(),
        oidc_issuer="http://localhost:8080/realms/luma",
        oidc_subject=str(uuid.uuid4()),
        display_name=name,
        role=role,
        health_facility="Puesto de salud El Tambo" if role == UserRole.HEALTH_WORKER else None,
    )


@pytest.fixture
def review_api_env(tmp_path):
    engine = create_engine(
        "sqlite://",
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )
    Base.metadata.create_all(engine)

    promoter = make_user(UserRole.HEALTH_WORKER, "Marcela Promotora")
    specialist = make_user(UserRole.CLINICAL_REVIEWER, "Dra. Sofía")
    admin = make_user(UserRole.ADMIN, "Andrés Admin")
    with Session(engine, expire_on_commit=False) as db:
        db.add_all((promoter, specialist, admin))
        db.commit()

    active_user = {"current": promoter}
    encoded_key = base64.urlsafe_b64encode(b"r" * 32).decode()
    settings = Settings(
        _env_file=None,
        storage_encryption_key=SecretStr(encoded_key),
        storage_path=tmp_path,
    )

    def override_db():
        with Session(engine, expire_on_commit=False) as db:
            yield db

    app.dependency_overrides[get_db] = override_db
    app.dependency_overrides[get_current_user] = lambda: active_user["current"]
    app.dependency_overrides[get_settings] = lambda: settings
    with TestClient(app) as client:
        yield client, active_user, promoter, specialist, admin
    app.dependency_overrides.clear()
    engine.dispose()


def upload_sample_case(
    client: TestClient,
    *,
    health_facility: str = "Puesto de salud El Tambo",
    predicted_class: str | None = "MALIGNANT",
    score_malignant: float = 0.78,
    consent_research: bool = False,
) -> str:
    case_id = str(uuid.uuid4())
    remaining = round(max(0.0, 1.0 - score_malignant), 4)
    payload = {
        "id": case_id,
        "health_facility": health_facility,
        "health_facility_code": "19256001",
        "body_zone": "LEFT_ARM",
        "evolution": "FROM_1_TO_6_MONTHS",
        "evolution_amount": 3,
        "evolution_unit": "MONTHS",
        "approx_age": 52,
        "approx_age_unit": "YEARS",
        "sex": "FEMALE",
        "consent_analysis": True,
        "consent_research": consent_research,
        "consent_method": "VERBAL_WITH_WITNESS",
        "witness_name": "Testigo Reservado",
        "consent_text_version": "v4",
        "consent_recorded_at": "2026-12-09T10:00:00Z",
        "predicted_class": predicted_class,
        "score_malignant": score_malignant,
        "score_benign": round(remaining * 0.6, 4),
        "score_non_neoplastic": round(remaining - round(remaining * 0.6, 4), 4),
        "model_version": "model_b_v1.3",
        "captured_at": "2026-12-09T10:05:00Z",
    }
    resp = client.post(
        "/api/v1/cases",
        data={"case_json": json.dumps(payload)},
        files={"image_file": ("lesion.png", PNG_BYTES, "image/png")},
    )
    assert resp.status_code == 201, resp.text
    return case_id


def test_specialist_lists_queue_by_priority_without_exposing_consent_evidence(review_api_env):
    client, active_user, _promoter, specialist, _admin = review_api_env
    benign_id = upload_sample_case(
        client,
        health_facility="Hospital Timbío",
        predicted_class="BENIGN",
        score_malignant=0.12,
    )
    urgent_id = upload_sample_case(
        client,
        health_facility="Puesto de salud El Tambo",
        predicted_class="MALIGNANT",
        score_malignant=0.81,
    )

    active_user["current"] = specialist
    queue_resp = client.get("/api/v1/reviews/queue")
    assert queue_resp.status_code == 200
    items = queue_resp.json()
    assert [item["id"] for item in items] == [urgent_id, benign_id]
    assert "witness_name" not in items[0]
    assert "signature_object_key" not in items[0]

    filtered = client.get("/api/v1/reviews/queue", params={"health_facility": "Timbío"})
    assert filtered.status_code == 200
    assert [item["id"] for item in filtered.json()] == [benign_id]


def test_submit_review_updates_status_and_deletes_photo_when_no_research_consent(review_api_env):
    client, active_user, promoter, specialist, _admin = review_api_env
    case_id = upload_sample_case(
        client,
        predicted_class=None,
        score_malignant=0.41,
        consent_research=False,
    )

    active_user["current"] = specialist
    detail_resp = client.get(f"/api/v1/reviews/cases/{case_id}")
    assert detail_resp.status_code == 200
    assert detail_resp.json()["image_available"] is True

    review_resp = client.post(
        f"/api/v1/reviews/cases/{case_id}",
        json={
            "final_label": "MALIGNANT",
            "fitzpatrick_group": "V_VI", "suggested_action": "PRIORITY_MEDICAL_EVALUATION",
            "comment": "Lesión pigmentada asimétrica; priorizar dermatología.",
            "candidate_for_training": False,
        },
    )
    assert review_resp.status_code == 201, review_resp.text
    body = review_resp.json()
    assert body["reviewer_user_id"] == str(specialist.id)
    assert body["outcome"] == "CORRECTED"
    assert body["suggested_action"] == "PRIORITY_MEDICAL_EVALUATION"

    # Ya no aparece en la cola pendiente, pasa al historial y la imagen se borró
    assert client.get("/api/v1/reviews/queue").json() == []
    history = client.get("/api/v1/reviews/history").json()
    assert len(history) == 1
    assert history[0]["case_id"] == case_id
    assert history[0]["health_facility_code"] == "19256001"
    assert client.get(f"/api/v1/cases/{case_id}/image").status_code == 404

    # El Promotor dueño ahora ve su caso como REVIEWED
    active_user["current"] = promoter
    mine = client.get("/api/v1/cases/mine").json()
    assert mine[0]["status"] == "REVIEWED"
    assert mine[0]["image_available"] is False
    # Recibe la acción sugerida, pero no el comentario clínico ni quién revisó.
    assert mine[0]["suggested_action"] == "PRIORITY_MEDICAL_EVALUATION"
    assert mine[0]["reviewed_at"] is not None
    assert "comment" not in mine[0]
    assert "reviewer_user_id" not in mine[0]


def test_promoter_sees_no_suggested_action_before_review(review_api_env):
    client, active_user, promoter, _specialist, _admin = review_api_env
    upload_sample_case(client)

    active_user["current"] = promoter
    mine = client.get("/api/v1/cases/mine").json()
    assert mine[0]["status"] == "SUBMITTED"
    assert mine[0]["suggested_action"] is None
    assert mine[0]["reviewed_at"] is None


def test_submit_review_requires_suggested_action(review_api_env):
    client, active_user, _promoter, specialist, _admin = review_api_env
    case_id = upload_sample_case(client)

    active_user["current"] = specialist
    missing = client.post(
        f"/api/v1/reviews/cases/{case_id}",
        json={"final_label": "BENIGN", "fitzpatrick_group": "I_II"},
    )
    assert missing.status_code == 422
    invalid = client.post(
        f"/api/v1/reviews/cases/{case_id}",
        json={"final_label": "BENIGN", "fitzpatrick_group": "I_II", "suggested_action": "REMITIR"},
    )
    assert invalid.status_code == 422
    # Sigue pendiente: un intento inválido no revisa el caso.
    assert len(client.get("/api/v1/reviews/queue").json()) == 1


def test_submit_review_blocks_duplicate_and_training_without_research_consent(review_api_env):
    client, active_user, _promoter, specialist, _admin = review_api_env
    case_id = upload_sample_case(client, consent_research=False)

    active_user["current"] = specialist
    unconsented = client.post(
        f"/api/v1/reviews/cases/{case_id}",
        json={
            "final_label": "MALIGNANT",
            "fitzpatrick_group": "III_IV", "suggested_action": "PRIORITY_MEDICAL_EVALUATION",
            "candidate_for_training": True,
        },
    )
    assert unconsented.status_code == 422

    first_ok = client.post(
        f"/api/v1/reviews/cases/{case_id}",
        json={
            "final_label": "MALIGNANT",
            "fitzpatrick_group": "III_IV", "suggested_action": "PRIORITY_MEDICAL_EVALUATION",
            "candidate_for_training": False,
        },
    )
    assert first_ok.status_code == 201

    duplicate = client.post(
        f"/api/v1/reviews/cases/{case_id}",
        json={
            "final_label": "BENIGN",
            "fitzpatrick_group": "III_IV", "suggested_action": "PRIORITY_MEDICAL_EVALUATION",
            "candidate_for_training": False,
        },
    )
    assert duplicate.status_code == 409


def test_non_specialist_roles_receive_403_on_review_endpoints(review_api_env):
    client, active_user, promoter, _specialist, admin = review_api_env
    case_id = upload_sample_case(client)

    for forbidden_user in (promoter, admin):
        active_user["current"] = forbidden_user
        assert client.get("/api/v1/reviews/queue").status_code == 403
        assert client.get(f"/api/v1/reviews/cases/{case_id}").status_code == 403
        assert (
            client.post(
                f"/api/v1/reviews/cases/{case_id}",
                json={"final_label": "BENIGN", "fitzpatrick_group": "I_II", "suggested_action": "PRIORITY_MEDICAL_EVALUATION"},
            ).status_code
            == 403
        )
        assert client.get("/api/v1/reviews/history").status_code == 403