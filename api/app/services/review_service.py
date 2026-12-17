import logging
import uuid
from datetime import datetime, timezone

from sqlalchemy import case as sql_case, func, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.core.storage import EncryptedLocalStorage
from app.db.models.case import Case, CaseStatus, LesionClass
from app.db.models.review import ClinicalReview
from app.db.models.user import User
from app.schemas.review import (
    ReviewCreateRequest,
    ReviewOutcome,
    compute_review_outcome,
    ensure_training_consent,
)
from app.services.case_service import case_has_image

logger = logging.getLogger(__name__)


class CaseNotFoundError(Exception):
    pass


class CaseAlreadyReviewedError(Exception):
    pass


class TrainingConsentNotGrantedError(Exception):
    pass


def _escape_like(term: str) -> str:
    return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")


def reviewable_case_response_data(case: Case) -> dict[str, object]:
    """Construye la proyección anónima de `cases` (nunca expone `consent_evidence`)."""
    return {
        "id": case.id,
        "health_facility": case.health_facility,
        "health_facility_code": case.health_facility_code,
        "body_zone": case.body_zone,
        "evolution": case.evolution,
        "evolution_amount": case.evolution_amount,
        "evolution_unit": case.evolution_unit,
        "approx_age": case.approx_age,
        "approx_age_unit": case.approx_age_unit,
        "sex": case.sex,
        "consent_research": case.consent_research,
        "predicted_class": case.predicted_class,
        "score_malignant": case.score_malignant,
        "score_benign": case.score_benign,
        "score_non_neoplastic": case.score_non_neoplastic,
        "model_version": case.model_version,
        "status": case.status,
        "captured_at": case.captured_at,
        "received_at": case.received_at,
        "image_available": case_has_image(case),
    }


def review_response_data(review: ClinicalReview, case: Case) -> dict[str, object]:
    return {
        "id": review.id,
        "case_id": review.case_id,
        "reviewer_user_id": review.reviewer_user_id,
        "health_facility": case.health_facility,
        "health_facility_code": case.health_facility_code,
        "predicted_class": case.predicted_class,
        "final_label": review.final_label,
        "fitzpatrick_group": review.fitzpatrick_group,
        "outcome": review.outcome,
        "suggested_action": review.suggested_action,
        "comment": review.comment,
        "candidate_for_training": review.candidate_for_training,
        "reviewed_at": review.reviewed_at,
    }


def list_pending_review_cases(
    db: Session,
    *,
    health_facility: str | None = None,
    predicted_class: LesionClass | None = None,
    sort_by: str = "priority",
    limit: int = 50,
    offset: int = 0,
) -> list[dict[str, object]]:
    query = select(Case).where(
        Case.consent_analysis.is_(True),
        Case.status == CaseStatus.SUBMITTED,
    )
    if health_facility:
        escaped = _escape_like(health_facility.strip())
        query = query.where(Case.health_facility.ilike(f"%{escaped}%", escape="\\"))
    if predicted_class is not None:
        query = query.where(Case.predicted_class == predicted_class)

    if sort_by == "received_at":
        query = query.order_by(Case.received_at.desc())
    else:
        malignant_rank = sql_case(
            (Case.predicted_class == LesionClass.MALIGNANT, 1),
            else_=0,
        )
        query = query.order_by(
            malignant_rank.desc(),
            Case.score_malignant.desc(),
            Case.received_at.desc(),
        )

    cases = db.scalars(query.offset(offset).limit(limit)).all()
    return [reviewable_case_response_data(item) for item in cases]


def get_case_for_review(db: Session, case_id: uuid.UUID) -> dict[str, object]:
    case = db.get(Case, case_id)
    if case is None or not case.consent_analysis:
        raise CaseNotFoundError
    return reviewable_case_response_data(case)


def submit_clinical_review(
    db: Session,
    *,
    case_id: uuid.UUID,
    reviewer: User,
    payload: ReviewCreateRequest,
    storage: EncryptedLocalStorage | None,
) -> dict[str, object]:
    case = db.get(Case, case_id)
    if case is None or not case.consent_analysis:
        raise CaseNotFoundError

    existing_review = db.scalar(
        select(ClinicalReview).where(ClinicalReview.case_id == case_id),
    )
    if case.status == CaseStatus.REVIEWED or existing_review is not None:
        raise CaseAlreadyReviewedError

    try:
        ensure_training_consent(
            consent_research=case.consent_research,
            candidate_for_training=payload.candidate_for_training,
        )
    except ValueError as error:
        raise TrainingConsentNotGrantedError(str(error)) from error

    outcome = compute_review_outcome(
        predicted_class=case.predicted_class,
        final_label=payload.final_label,
    )
    review = ClinicalReview(
        case_id=case.id,
        reviewer_user_id=reviewer.id,
        final_label=payload.final_label,
        fitzpatrick_group=payload.fitzpatrick_group,
        outcome=outcome,
        suggested_action=payload.suggested_action,
        comment=payload.comment,
        candidate_for_training=payload.candidate_for_training,
    )
    case.status = CaseStatus.REVIEWED

    image_key_to_delete: str | None = None
    if not case.consent_research and case.image_object_key is not None and case.image_deleted_at is None:
        image_key_to_delete = case.image_object_key
        case.image_deleted_at = datetime.now(timezone.utc)

    db.add(review)
    try:
        db.commit()
    except IntegrityError as error:
        db.rollback()
        raise CaseAlreadyReviewedError from error

    if image_key_to_delete is not None and storage is not None:
        try:
            storage.delete(image_key_to_delete)
        except OSError:
            logger.error("No se pudo eliminar el archivo de imagen tras revisión sin consentimiento de investigación")

    db.refresh(review)
    return review_response_data(review, case)


def list_completed_reviews(
    db: Session,
    *,
    limit: int = 50,
    offset: int = 0,
) -> list[dict[str, object]]:
    rows = db.execute(
        select(ClinicalReview, Case)
        .join(Case, ClinicalReview.case_id == Case.id)
        .order_by(ClinicalReview.reviewed_at.desc())
        .offset(offset)
        .limit(limit),
    ).all()
    return [review_response_data(review, case) for review, case in rows]


def summarize_facility_review_states(
    db: Session,
    *,
    received_from: datetime | None = None,
    received_to: datetime | None = None,
) -> list[dict[str, object]]:
    """Agrega casos recibidos, pendientes (SUBMITTED) y validados (REVIEWED) por sede."""
    query = (
        select(
            Case.health_facility,
            Case.health_facility_code,
            func.count(Case.id).label("received_count"),
            func.sum(
                sql_case((Case.status == CaseStatus.SUBMITTED, 1), else_=0),
            ).label("pending_review_count"),
            func.sum(
                sql_case((Case.status == CaseStatus.REVIEWED, 1), else_=0),
            ).label("reviewed_count"),
            func.sum(
                sql_case(
                    (ClinicalReview.outcome == ReviewOutcome.CONFIRMED, 1),
                    else_=0,
                ),
            ).label("confirmed_count"),
            func.sum(
                sql_case(
                    (ClinicalReview.outcome == ReviewOutcome.CORRECTED, 1),
                    else_=0,
                ),
            ).label("corrected_count"),
        )
        .outerjoin(ClinicalReview, ClinicalReview.case_id == Case.id)
        .where(Case.consent_analysis.is_(True))
    )
    if received_from is not None:
        query = query.where(Case.received_at >= received_from)
    if received_to is not None:
        query = query.where(Case.received_at <= received_to)

    rows = db.execute(
        query.group_by(Case.health_facility, Case.health_facility_code).order_by(
            Case.health_facility.asc(),
        ),
    ).all()

    return [
        {
            "health_facility": row.health_facility,
            "health_facility_code": row.health_facility_code,
            "received_count": int(row.received_count or 0),
            "pending_review_count": int(row.pending_review_count or 0),
            "reviewed_count": int(row.reviewed_count or 0),
            "confirmed_count": int(row.confirmed_count or 0),
            "corrected_count": int(row.corrected_count or 0),
            "unique_people_label": "No disponible",
        }
        for row in rows
    ]