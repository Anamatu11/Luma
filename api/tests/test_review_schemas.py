from datetime import datetime, timezone
from uuid import uuid4

import pytest
from pydantic import ValidationError

from app.db.models.case import (
    BodyZone,
    CaseStatus,
    Evolution,
    LesionClass,
    Sex,
    TimeUnit,
)
from app.schemas.review import (
    FitzpatrickGroup,
    ReviewableCaseResponse,
    ReviewCreateRequest,
    ReviewOutcome,
    SuggestedAction,
    compute_review_outcome,
    ensure_training_consent,
)


def test_review_create_requires_fitzpatrick_and_defaults_training_flag_false():
    req = ReviewCreateRequest(
        final_label=LesionClass.MALIGNANT,
        fitzpatrick_group=FitzpatrickGroup.V_VI,
        suggested_action=SuggestedAction.NO_CONSULTATION_NEEDED,
    )
    assert req.candidate_for_training is False
    assert req.comment is None


def test_review_create_rejects_missing_fitzpatrick():
    with pytest.raises(ValidationError):
        ReviewCreateRequest(final_label=LesionClass.BENIGN)  # type: ignore[call-arg]


def test_review_create_rejects_client_injected_reviewer_id_or_pii():
    with pytest.raises(ValidationError):
        ReviewCreateRequest(
            final_label=LesionClass.MALIGNANT,
            fitzpatrick_group=FitzpatrickGroup.III_IV,
            suggested_action=SuggestedAction.NO_CONSULTATION_NEEDED,
            reviewer_user_id=str(uuid4()),  # type: ignore[call-arg]
        )

    with pytest.raises(ValidationError):
        ReviewCreateRequest(
            final_label=LesionClass.MALIGNANT,
            fitzpatrick_group=FitzpatrickGroup.I_II,
            suggested_action=SuggestedAction.NO_CONSULTATION_NEEDED,
            patient_name="Dato no permitido",  # type: ignore[call-arg]
        )


def test_ensure_training_consent_blocks_without_research_consent():
    ensure_training_consent(consent_research=False, candidate_for_training=False)
    ensure_training_consent(consent_research=True, candidate_for_training=True)
    with pytest.raises(ValueError):
        ensure_training_consent(consent_research=False, candidate_for_training=True)


def test_compute_review_outcome_confirmed_vs_corrected():
    assert (
        compute_review_outcome(
            predicted_class=LesionClass.MALIGNANT,
            final_label=LesionClass.MALIGNANT,
        )
        == ReviewOutcome.CONFIRMED
    )
    assert (
        compute_review_outcome(
            predicted_class=LesionClass.BENIGN,
            final_label=LesionClass.MALIGNANT,
        )
        == ReviewOutcome.CORRECTED
    )
    assert (
        compute_review_outcome(
            predicted_class=None,
            final_label=LesionClass.NON_NEOPLASTIC,
        )
        == ReviewOutcome.CORRECTED
    )


def test_reviewable_case_preserves_scores_when_inconclusive():
    now = datetime.now(timezone.utc)
    case = ReviewableCaseResponse(
        id=uuid4(),
        health_facility="Puesto de salud El Tambo",
        health_facility_code="19256001",
        body_zone=BodyZone.LEFT_ARM,
        evolution=Evolution.FROM_1_TO_6_MONTHS,
        approx_age=52,
        approx_age_unit=TimeUnit.YEARS,
        sex=Sex.FEMALE,
        consent_research=True,
        predicted_class=None,
        score_malignant=0.41,
        score_benign=0.36,
        score_non_neoplastic=0.23,
        model_version="model_b_v1.3",
        status=CaseStatus.SUBMITTED,
        captured_at=now,
        received_at=now,
        image_available=True,
    )
    assert case.predicted_class is None
    assert case.score_malignant == pytest.approx(0.41)

def test_review_create_requires_a_valid_suggested_action():
    with pytest.raises(ValidationError):
        ReviewCreateRequest(
            final_label=LesionClass.BENIGN,
            fitzpatrick_group=FitzpatrickGroup.I_II,
        )  # type: ignore[call-arg]
    with pytest.raises(ValidationError):
        ReviewCreateRequest(
            final_label=LesionClass.BENIGN,
            fitzpatrick_group=FitzpatrickGroup.I_II,
            suggested_action="REMITIR_A_DERMATOLOGIA",  # type: ignore[arg-type]
        )
