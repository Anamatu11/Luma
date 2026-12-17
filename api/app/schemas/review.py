"""Contratos Pydantic del módulo Especialista (CLINICAL_REVIEWER) — Sprint 0."""

from datetime import datetime
from enum import StrEnum
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field

from app.db.models.case import (
    BodyZone,
    CaseStatus,
    Evolution,
    LesionClass,
    Sex,
    TimeUnit,
)


class FitzpatrickGroup(StrEnum):
    I_II = "I_II"
    III_IV = "III_IV"
    V_VI = "V_VI"


class ReviewOutcome(StrEnum):
    CONFIRMED = "CONFIRMED"
    CORRECTED = "CORRECTED"


class SuggestedAction(StrEnum):
    """Acción sugerida al Promotor tras la revisión. No es diagnóstico ni remisión:
    el Promotor orienta a la persona a consulta y el médico general decide."""

    PRIORITY_MEDICAL_EVALUATION = "PRIORITY_MEDICAL_EVALUATION"
    NON_URGENT_MEDICAL_EVALUATION = "NON_URGENT_MEDICAL_EVALUATION"
    NO_CONSULTATION_NEEDED = "NO_CONSULTATION_NEEDED"


def compute_review_outcome(
    predicted_class: LesionClass | None,
    final_label: LesionClass,
) -> ReviewOutcome:
    """Determina si el dictamen del Especialista confirmó o corrigió la salida original."""
    if predicted_class is not None and predicted_class == final_label:
        return ReviewOutcome.CONFIRMED
    return ReviewOutcome.CORRECTED


def ensure_training_consent(consent_research: bool, candidate_for_training: bool) -> None:
    """Impide proponer un caso para entrenamiento si el paciente no autorizó investigación."""
    if candidate_for_training and not consent_research:
        raise ValueError(
            "El caso no cuenta con consentimiento de investigación para entrenamiento"
        )


class ReviewCreateRequest(BaseModel):
    """
    Cuerpo enviado por Android al registrar una revisión clínica (F2.2).
    - Prohibido enviar `reviewer_user_id` o datos personales (`extra='forbid'`).
    - FastAPI extrae `reviewer_user_id` exclusivamente desde el token OIDC verificado.
    """

    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)

    final_label: LesionClass
    fitzpatrick_group: FitzpatrickGroup
    suggested_action: SuggestedAction
    comment: str | None = Field(default=None, max_length=1000)
    candidate_for_training: bool = Field(
        default=False,
        description="Elegibilidad para futuros experimentos; nunca reentrena automáticamente.",
    )


class ReviewableCaseResponse(BaseModel):
    """Proyección anónima de `cases` para la bandeja (F2.1) y detalle (F2.2) del Especialista."""

    model_config = ConfigDict(extra="forbid", from_attributes=True)

    id: UUID
    health_facility: str = Field(min_length=1, max_length=250)
    health_facility_code: str | None = Field(default=None, max_length=20)
    body_zone: BodyZone
    evolution: Evolution
    evolution_amount: int | None = None
    evolution_unit: TimeUnit | None = None
    approx_age: int = Field(ge=0, le=40150)
    approx_age_unit: TimeUnit = TimeUnit.YEARS
    sex: Sex
    consent_research: bool
    predicted_class: LesionClass | None = None
    score_malignant: float = Field(ge=0.0, le=1.0)
    score_benign: float = Field(ge=0.0, le=1.0)
    score_non_neoplastic: float = Field(ge=0.0, le=1.0)
    model_version: str = Field(min_length=1, max_length=64)
    status: CaseStatus
    captured_at: datetime
    received_at: datetime
    image_available: bool


class ReviewResponse(BaseModel):
    """Respuesta inmutable tras guardar o consultar una revisión clínica (F2.3 y F2.4)."""

    model_config = ConfigDict(extra="forbid", from_attributes=True)

    id: UUID
    case_id: UUID
    reviewer_user_id: UUID
    health_facility: str
    # Código REPS de la sede; la app lo usa para ubicar sede y municipio en su catálogo.
    health_facility_code: str | None = None
    predicted_class: LesionClass | None = None
    final_label: LesionClass
    fitzpatrick_group: FitzpatrickGroup
    outcome: ReviewOutcome
    # null solo en revisiones anteriores a la migración 0005.
    suggested_action: SuggestedAction | None = None
    comment: str | None = None
    candidate_for_training: bool
    reviewed_at: datetime


class FacilityReviewSummaryResponse(BaseModel):
    """Conteo agregado por sede para coordinar con Administración (Sprint 5A).

    No expone datos personales y distingue explícitamente casos de personas únicas.
    """

    model_config = ConfigDict(extra="forbid")

    health_facility: str
    health_facility_code: str | None = None
    received_count: int = Field(ge=0)
    pending_review_count: int = Field(ge=0)
    reviewed_count: int = Field(ge=0)
    confirmed_count: int = Field(ge=0)
    corrected_count: int = Field(ge=0)
    unique_people_label: str = "No disponible"