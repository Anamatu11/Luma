import uuid
from datetime import datetime
from enum import StrEnum

from sqlalchemy import CheckConstraint, DateTime, Enum, Float, ForeignKey, SmallInteger, String, func
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base


def _enum(enum_cls: type[StrEnum], name: str) -> Enum:
    # Se guarda como texto con CHECK (no ENUM nativo de PostgreSQL) para que agregar
    # valores después sea una migración simple.
    return Enum(enum_cls, name=name, native_enum=False, create_constraint=True, length=32)


class BodyZone(StrEnum):
    """F1.3 · Zona del cuerpo (silueta)."""

    HEAD_NECK = "HEAD_NECK"
    TRUNK = "TRUNK"
    RIGHT_ARM = "RIGHT_ARM"
    LEFT_ARM = "LEFT_ARM"
    RIGHT_LEG = "RIGHT_LEG"
    LEFT_LEG = "LEFT_LEG"


class Evolution(StrEnum):
    """F1.3 · Tiempo de evolución."""

    UNDER_1_MONTH = "UNDER_1_MONTH"
    FROM_1_TO_6_MONTHS = "FROM_1_TO_6_MONTHS"
    OVER_6_MONTHS = "OVER_6_MONTHS"
    UNKNOWN = "UNKNOWN"


class Sex(StrEnum):
    """F1.3 · Sexo."""

    FEMALE = "FEMALE"
    MALE = "MALE"
    UNDISCLOSED = "UNDISCLOSED"


class ConsentMethod(StrEnum):
    """F1.2 paso 3 · Cómo se registró la aceptación."""

    SIGNATURE = "SIGNATURE"
    VERBAL_WITH_WITNESS = "VERBAL_WITH_WITNESS"


class LesionClass(StrEnum):
    """Mismos valores que LesionClass en Android."""

    MALIGNANT = "MALIGNANT"
    BENIGN = "BENIGN"
    NON_NEOPLASTIC = "NON_NEOPLASTIC"


class CaseStatus(StrEnum):
    """Estado del caso en el servidor. Se alinea con CaseStatus de Laura (F2)."""

    SUBMITTED = "SUBMITTED"
    REVIEWED = "REVIEWED"


class Case(Base):
    """Caso anonimizado enviado por un Promotor.

    No contiene nombre ni documento del paciente. La foto NO se guarda en la base:
    solo su ubicación (carpeta storage/ en desarrollo, Huawei Cloud OBS en producción).
    """

    __tablename__ = "cases"
    __table_args__ = (
        CheckConstraint("consent_analysis", name="consent_analysis_required"),
        CheckConstraint("approx_age BETWEEN 0 AND 110", name="approx_age_range"),
        CheckConstraint("score_malignant BETWEEN 0 AND 1", name="score_malignant_range"),
        CheckConstraint("score_benign BETWEEN 0 AND 1", name="score_benign_range"),
        CheckConstraint(
            "score_non_neoplastic BETWEEN 0 AND 1", name="score_non_neoplastic_range",
        ),
    )

    # UUID creado en el teléfono: permite reenviar sin duplicar (idempotencia).
    id: Mapped[uuid.UUID] = mapped_column(primary_key=True)
    created_by_user_id: Mapped[uuid.UUID] = mapped_column(ForeignKey("users.id"), index=True)
    health_facility: Mapped[str] = mapped_column(String(250), index=True)

    # F1.3 · Datos del caso
    body_zone: Mapped[BodyZone] = mapped_column(_enum(BodyZone, "body_zone"))
    evolution: Mapped[Evolution] = mapped_column(_enum(Evolution, "evolution"))
    approx_age: Mapped[int] = mapped_column(SmallInteger)
    sex: Mapped[Sex] = mapped_column(_enum(Sex, "sex"))

    # F1.2 · Consentimiento (sin datos personales; la evidencia está en consent_evidence).
    consent_analysis: Mapped[bool]
    # Si es False, la foto se usa para el análisis y la revisión del Especialista, y se
    # borra después de revisada (image_deleted_at). El caso no puede ser candidato de entrenamiento.
    consent_research: Mapped[bool]
    consent_method: Mapped[ConsentMethod] = mapped_column(_enum(ConsentMethod, "consent_method"))

    # F1.5 / F1.6 · Resultado del modelo. predicted_class es null si fue no concluyente;
    # los 3 puntajes se guardan siempre (Laura los muestra en F2.2).
    predicted_class: Mapped[LesionClass | None] = mapped_column(_enum(LesionClass, "lesion_class"))
    score_malignant: Mapped[float] = mapped_column(Float)
    score_benign: Mapped[float] = mapped_column(Float)
    score_non_neoplastic: Mapped[float] = mapped_column(Float)
    model_version: Mapped[str] = mapped_column(String(64))

    # Ubicación de la foto (clave en storage/ u OBS). Nunca la foto en sí.
    image_object_key: Mapped[str | None] = mapped_column(String(512))
    # Cuándo se borró la foto (sin consentimiento de investigación: tras la revisión).
    image_deleted_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))

    status: Mapped[CaseStatus] = mapped_column(
        _enum(CaseStatus, "case_status"), default=CaseStatus.SUBMITTED, index=True,
    )
    captured_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    received_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(),
    )
