"""Pruebas de las tablas users y cases.

Usan SQLite en memoria (no necesitan Docker). Las restricciones CHECK y UNIQUE
se comportan igual que en PostgreSQL.
"""

import uuid
from datetime import UTC, datetime

import pytest
from sqlalchemy import create_engine
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.db.base import Base
from app.db.models import Case, ConsentEvidence, User
from app.db.models.case import BodyZone, CaseStatus, ConsentMethod, Evolution, LesionClass, Sex
from app.db.models.user import UserRole


@pytest.fixture
def db():
    engine = create_engine("sqlite://")
    Base.metadata.create_all(engine)
    with Session(engine) as session:
        yield session


def make_user(**overrides) -> User:
    values = dict(
        oidc_issuer="http://localhost:8080/realms/luma",
        oidc_subject=str(uuid.uuid4()),
        display_name="Promotora de prueba",
        role=UserRole.HEALTH_WORKER,
        health_facility="Puesto de salud de prueba",
    )
    return User(**(values | overrides))


def make_case(user: User, **overrides) -> Case:
    values = dict(
        id=uuid.uuid4(),
        created_by_user_id=user.id,
        health_facility="Puesto de salud de prueba",
        body_zone=BodyZone.LEFT_ARM,
        evolution=Evolution.FROM_1_TO_6_MONTHS,
        approx_age=45,
        sex=Sex.FEMALE,
        consent_analysis=True,
        consent_research=False,
        consent_method=ConsentMethod.SIGNATURE,
        predicted_class=None,
        score_malignant=0.40,
        score_benign=0.35,
        score_non_neoplastic=0.25,
        model_version="model-b-1.3",
        captured_at=datetime(2026, 12, 5, 10, 42, tzinfo=UTC),
    )
    return Case(**(values | overrides))


def save(db: Session, *rows) -> None:
    db.add_all(rows)
    db.commit()


def test_saves_inconclusive_case_with_its_three_scores(db):
    user = make_user()
    save(db, user)
    case = make_case(user)
    save(db, case)

    stored = db.get(Case, case.id)
    assert stored.predicted_class is None
    assert (stored.score_malignant, stored.score_benign, stored.score_non_neoplastic) == (
        0.40, 0.35, 0.25,
    )
    assert stored.status == CaseStatus.SUBMITTED
    assert stored.image_object_key is None
    assert stored.received_at is not None


def test_saves_conclusive_case(db):
    user = make_user()
    save(db, user)
    case = make_case(user, predicted_class=LesionClass.MALIGNANT, score_malignant=0.9,
                     score_benign=0.06, score_non_neoplastic=0.04)
    save(db, case)
    assert db.get(Case, case.id).predicted_class == LesionClass.MALIGNANT


def test_same_case_id_cannot_be_saved_twice(db):
    user = make_user()
    save(db, user)
    case_id = uuid.uuid4()
    first = make_case(user, id=case_id)
    duplicate = make_case(user, id=case_id)
    save(db, first)
    db.expunge(first)
    with pytest.raises(IntegrityError):
        save(db, duplicate)


@pytest.mark.parametrize(
    "overrides",
    [
        {"consent_analysis": False},
        {"approx_age": -1},
        {"approx_age": 40151},
        {"score_malignant": 1.5},
        {"score_benign": -0.1},
        {"score_non_neoplastic": 2.0},
    ],
)
def test_database_rejects_invalid_cases(db, overrides):
    user = make_user()
    save(db, user)
    with pytest.raises(IntegrityError):
        save(db, make_case(user, **overrides))


def test_oidc_identity_is_unique(db):
    save(db, make_user(oidc_subject="abc"))
    with pytest.raises(IntegrityError):
        save(db, make_user(oidc_subject="abc"))


def test_user_role_must_be_a_known_role(db):
    from sqlalchemy import text

    with pytest.raises(IntegrityError):
        db.execute(
            text(
                "INSERT INTO users (id, oidc_issuer, oidc_subject, display_name, role) "
                "VALUES (:id, 'iss', 'sub', 'x', 'SUPERUSER')"
            ),
            {"id": uuid.uuid4().hex},
        )
        db.commit()


def make_evidence(case: Case, **overrides) -> ConsentEvidence:
    values = dict(
        case_id=case.id,
        consent_text_version="v1",
        signature_object_key=None,
        witness_name="Testigo de prueba",
        recorded_at=datetime(2026, 12, 5, 10, 40, tzinfo=UTC),
    )
    return ConsentEvidence(**(values | overrides))


def test_consent_evidence_is_stored_apart_from_the_anonymous_case(db):
    user = make_user()
    save(db, user)
    case = make_case(user, consent_method=ConsentMethod.VERBAL_WITH_WITNESS)
    save(db, case)
    save(db, make_evidence(case))

    assert db.get(ConsentEvidence, case.id).witness_name == "Testigo de prueba"
    case_columns = set(Case.__table__.columns.keys())
    assert not {"witness_name", "signature_object_key"} & case_columns


def test_consent_evidence_needs_signature_or_witness(db):
    user = make_user()
    save(db, user)
    case = make_case(user)
    save(db, case)
    with pytest.raises(IntegrityError):
        save(db, make_evidence(case, witness_name=None, signature_object_key=None))
