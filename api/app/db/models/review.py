import uuid
from datetime import datetime
from enum import StrEnum

from sqlalchemy import DateTime, Enum, ForeignKey, String, false, func
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base
from app.db.models.case import LesionClass
from app.schemas.review import FitzpatrickGroup, ReviewOutcome, SuggestedAction


def _enum(enum_cls: type[StrEnum], name: str) -> Enum:
    return Enum(enum_cls, name=name, native_enum=False, create_constraint=True, length=32)


class ClinicalReview(Base):
    """Revisión clínica inmutable emitida por un Especialista (F2.2–F2.4).

    No sobrescribe `cases.predicted_class` ni los puntajes originales del modelo.
    `candidate_for_training` solo puede ser True cuando `cases.consent_research` es True.
    """

    __tablename__ = "clinical_reviews"

    id: Mapped[uuid.UUID] = mapped_column(primary_key=True, default=uuid.uuid4)
    case_id: Mapped[uuid.UUID] = mapped_column(ForeignKey("cases.id"), unique=True, index=True)
    reviewer_user_id: Mapped[uuid.UUID] = mapped_column(ForeignKey("users.id"), index=True)

    final_label: Mapped[LesionClass] = mapped_column(_enum(LesionClass, "final_label"))
    fitzpatrick_group: Mapped[FitzpatrickGroup] = mapped_column(
        _enum(FitzpatrickGroup, "fitzpatrick_group"),
    )
    outcome: Mapped[ReviewOutcome] = mapped_column(_enum(ReviewOutcome, "review_outcome"))
    # Acción sugerida al Promotor (no es diagnóstico ni remisión). Null en revisiones previas a 0005.
    suggested_action: Mapped[SuggestedAction | None] = mapped_column(
        _enum(SuggestedAction, "suggested_action"),
    )
    comment: Mapped[str | None] = mapped_column(String(1000))
    candidate_for_training: Mapped[bool] = mapped_column(default=False, server_default=false())
    reviewed_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(),
    )