from datetime import datetime
from typing import Annotated, Literal
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session

from app.core.auth import require_role
from app.core.config import Settings, get_settings
from app.core.storage import EncryptedLocalStorage, StorageConfigurationError
from app.db.models.case import LesionClass
from app.db.models.user import User, UserRole
from app.db.session import get_db
from app.schemas.review import (
    FacilityReviewSummaryResponse,
    ReviewableCaseResponse,
    ReviewCreateRequest,
    ReviewResponse,
)
from app.services.review_service import (
    CaseAlreadyReviewedError,
    CaseNotFoundError,
    TrainingConsentNotGrantedError,
    get_case_for_review,
    list_completed_reviews,
    list_pending_review_cases,
    submit_clinical_review,
    summarize_facility_review_states,
)

router = APIRouter(
    prefix="/api/v1/reviews",
    tags=["reviews"],
)

SpecialistUser = Annotated[User, Depends(require_role(UserRole.CLINICAL_REVIEWER))]


@router.get("/queue", response_model=list[ReviewableCaseResponse])
def get_review_queue(
    _reviewer: SpecialistUser,
    db: Annotated[Session, Depends(get_db)],
    health_facility: str | None = Query(default=None, max_length=250),
    predicted_class: LesionClass | None = Query(default=None),
    sort_by: Literal["priority", "received_at"] = Query(default="priority"),
    limit: int = Query(default=50, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
) -> list[ReviewableCaseResponse]:
    rows = list_pending_review_cases(
        db,
        health_facility=health_facility,
        predicted_class=predicted_class,
        sort_by=sort_by,
        limit=limit,
        offset=offset,
    )
    return [ReviewableCaseResponse(**row) for row in rows]


@router.get("/cases/{case_id}", response_model=ReviewableCaseResponse)
def get_review_case_detail(
    case_id: UUID,
    _reviewer: SpecialistUser,
    db: Annotated[Session, Depends(get_db)],
) -> ReviewableCaseResponse:
    try:
        data = get_case_for_review(db, case_id)
    except CaseNotFoundError as error:
        raise HTTPException(status_code=404, detail="Caso no encontrado") from error
    return ReviewableCaseResponse(**data)


@router.post("/cases/{case_id}", response_model=ReviewResponse, status_code=201)
def create_clinical_review(
    case_id: UUID,
    payload: ReviewCreateRequest,
    reviewer: SpecialistUser,
    db: Annotated[Session, Depends(get_db)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> ReviewResponse:
    storage: EncryptedLocalStorage | None = None
    if settings.storage_encryption_key is not None:
        try:
            storage = EncryptedLocalStorage.from_settings(settings)
        except StorageConfigurationError as error:
            raise HTTPException(
                status_code=503,
                detail="El almacenamiento cifrado no está configurado",
            ) from error

    try:
        data = submit_clinical_review(
            db,
            case_id=case_id,
            reviewer=reviewer,
            payload=payload,
            storage=storage,
        )
    except CaseNotFoundError as error:
        raise HTTPException(status_code=404, detail="Caso no encontrado") from error
    except CaseAlreadyReviewedError as error:
        raise HTTPException(
            status_code=409,
            detail="El caso ya cuenta con una revisión clínica registrada",
        ) from error
    except TrainingConsentNotGrantedError as error:
        raise HTTPException(status_code=422, detail=str(error)) from error
    return ReviewResponse(**data)


@router.get("/history", response_model=list[ReviewResponse])
def get_reviewed_history(
    _reviewer: SpecialistUser,
    db: Annotated[Session, Depends(get_db)],
    limit: int = Query(default=50, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
) -> list[ReviewResponse]:
    rows = list_completed_reviews(db, limit=limit, offset=offset)
    return [ReviewResponse(**row) for row in rows]


@router.get("/facility-summary", response_model=list[FacilityReviewSummaryResponse])
def get_facility_review_summary(
    _admin: Annotated[User, Depends(require_role(UserRole.ADMIN))],
    db: Annotated[Session, Depends(get_db)],
    received_from: datetime | None = Query(default=None),
    received_to: datetime | None = Query(default=None),
) -> list[FacilityReviewSummaryResponse]:
    rows = summarize_facility_review_states(
        db,
        received_from=received_from,
        received_to=received_to,
    )
    return [FacilityReviewSummaryResponse(**row) for row in rows]


__all__ = ["router"]