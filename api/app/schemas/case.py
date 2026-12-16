from datetime import datetime
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, field_validator, model_validator

from app.db.models.case import (
    BodyZone,
    CaseStatus,
    ConsentMethod,
    ConsentSigner,
    Evolution,
    LesionClass,
    Sex,
    TimeUnit,
)
from app.schemas.review import SuggestedAction

AGE_LIMITS = {
    TimeUnit.DAYS: 110 * 365,
    TimeUnit.WEEKS: 110 * 365 // 7,
    TimeUnit.MONTHS: 110 * 12,
    TimeUnit.YEARS: 110,
}
UNIT_DAYS = {
    TimeUnit.DAYS: 1,
    TimeUnit.WEEKS: 7,
    TimeUnit.MONTHS: 30,
    TimeUnit.YEARS: 365,
}
ADULT_AGE_DAYS = 18 * 365
# Textos anteriores a v5 no preguntaban quién firma; esos casos pueden llegar sin consent_signer.
LEGACY_CONSENT_TEXT_VERSIONS = frozenset({"v1", "v2", "v3", "v4"})


class CaseCreate(BaseModel):
    model_config = ConfigDict(str_strip_whitespace=True)

    id: UUID
    health_facility: str = Field(min_length=1, max_length=250)
    health_facility_code: str | None = Field(default=None, max_length=20)
    body_zone: BodyZone
    evolution: Evolution
    evolution_amount: int | None = Field(default=None, ge=1, le=9999)
    evolution_unit: TimeUnit | None = None
    approx_age: int = Field(ge=0, le=40150)
    approx_age_unit: TimeUnit = TimeUnit.YEARS
    sex: Sex
    consent_analysis: bool
    consent_research: bool
    consent_method: ConsentMethod
    consent_signer: ConsentSigner | None = None
    witness_name: str | None = Field(default=None, max_length=120)
    consent_text_version: str = Field(min_length=1, max_length=32)
    consent_recorded_at: datetime
    predicted_class: LesionClass | None
    score_malignant: float = Field(ge=0, le=1)
    score_benign: float = Field(ge=0, le=1)
    score_non_neoplastic: float = Field(ge=0, le=1)
    model_version: str = Field(min_length=1, max_length=64)
    captured_at: datetime

    @field_validator("health_facility")
    @classmethod
    def facility_must_not_be_blank(cls, value: str) -> str:
        if not value:
            raise ValueError("La sede de salud es obligatoria")
        return value

    @field_validator("consent_recorded_at", "captured_at")
    @classmethod
    def timestamps_must_include_timezone(cls, value: datetime) -> datetime:
        if value.tzinfo is None or value.utcoffset() is None:
            raise ValueError("La fecha debe incluir zona horaria")
        return value

    @model_validator(mode="after")
    def validate_case_contract(self) -> "CaseCreate":
        if self.approx_age > AGE_LIMITS[self.approx_age_unit]:
            raise ValueError("La edad aproximada debe ser equivalente a 110 años o menos")

        if (self.evolution_amount is None) != (self.evolution_unit is None):
            raise ValueError("La duración exacta requiere cantidad y unidad")
        if self.evolution_amount is not None and self.evolution_unit is not None:
            duration_days = self.evolution_amount * UNIT_DAYS[self.evolution_unit]
            if duration_days < 30:
                expected_evolution = Evolution.UNDER_1_MONTH
            elif duration_days <= 180:
                expected_evolution = Evolution.FROM_1_TO_6_MONTHS
            else:
                expected_evolution = Evolution.OVER_6_MONTHS
            if self.evolution != expected_evolution:
                raise ValueError("La categoría no corresponde a la duración exacta")

        if not self.consent_analysis:
            raise ValueError("Se requiere autorización para el análisis")
        if self.consent_method == ConsentMethod.VERBAL_WITH_WITNESS:
            if not self.witness_name:
                raise ValueError("La aceptación verbal requiere el nombre del testigo")
        elif self.witness_name is not None:
            raise ValueError("La firma no debe incluir datos de un testigo")

        if self.consent_signer is None:
            if self.consent_text_version not in LEGACY_CONSENT_TEXT_VERSIONS:
                raise ValueError("Debe indicarse quién autoriza el consentimiento")
        else:
            is_minor = self.approx_age * UNIT_DAYS[self.approx_age_unit] < ADULT_AGE_DAYS
            if is_minor and self.consent_signer != ConsentSigner.LEGAL_REPRESENTATIVE:
                raise ValueError("Un menor de 18 años debe ser autorizado por su representante legal")
            if not is_minor and self.consent_signer != ConsentSigner.SELF:
                raise ValueError("Una persona mayor de edad debe autorizar por sí misma")
        return self


class CaseSubmissionResponse(BaseModel):
    id: UUID
    status: CaseStatus
    received_at: datetime
    image_available: bool


class MyCaseResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: UUID
    health_facility: str
    health_facility_code: str | None
    body_zone: BodyZone
    evolution: Evolution
    evolution_amount: int | None
    evolution_unit: TimeUnit | None
    approx_age: int
    approx_age_unit: TimeUnit
    sex: Sex
    predicted_class: LesionClass | None
    status: CaseStatus
    captured_at: datetime
    received_at: datetime
    image_available: bool
    # Revisión del Especialista visible para el Promotor dueño del caso (sin datos del revisor).
    suggested_action: SuggestedAction | None = None
    reviewed_at: datetime | None = None
