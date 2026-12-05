import uuid
from datetime import datetime

from sqlalchemy import CheckConstraint, DateTime, ForeignKey, String, func
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base


class ConsentEvidence(Base):
    """Evidencia del consentimiento de un caso (F1.2 · paso 3).

    Contiene DATOS PERSONALES (firma o nombre del testigo), por eso está separada de
    `cases`, que es anónima. Solo debe consultarse para auditoría (rol Administrador);
    los endpoints de revisión clínica nunca la exponen. Ley 1581 de 2012: la autorización
    debe poder consultarse posteriormente.
    """

    __tablename__ = "consent_evidence"
    __table_args__ = (
        CheckConstraint(
            "witness_name IS NOT NULL OR signature_object_key IS NOT NULL",
            name="has_signature_or_witness",
        ),
    )

    case_id: Mapped[uuid.UUID] = mapped_column(ForeignKey("cases.id"), primary_key=True)
    # Versión del texto de consentimiento leído al paciente (p. ej. "v1").
    consent_text_version: Mapped[str] = mapped_column(String(32))
    # Firma en pantalla: imagen cifrada en storage/ u OBS. Aquí solo su ubicación.
    signature_object_key: Mapped[str | None] = mapped_column(String(512))
    # Aceptación verbal: nombre del testigo.
    witness_name: Mapped[str | None] = mapped_column(String(120))
    recorded_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    received_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(),
    )
