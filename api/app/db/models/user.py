import uuid
from datetime import datetime
from enum import StrEnum

from sqlalchemy import DateTime, Enum, String, UniqueConstraint, func, true
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base


class UserRole(StrEnum):
    """Mismos valores que UserRole en Android."""

    HEALTH_WORKER = "HEALTH_WORKER"
    CLINICAL_REVIEWER = "CLINICAL_REVIEWER"
    ADMIN = "ADMIN"


class User(Base):
    """Usuario interno de LUMA.

    La identidad la valida el proveedor OIDC (Keycloak, Sprint 3) y se enlaza por
    (oidc_issuer, oidc_subject). El rol pertenece a LUMA, no al token ni a la app.
    No se guardan contraseñas ni tokens.
    """

    __tablename__ = "users"
    __table_args__ = (UniqueConstraint("oidc_issuer", "oidc_subject", name="uq_users_oidc_identity"),)

    id: Mapped[uuid.UUID] = mapped_column(primary_key=True, default=uuid.uuid4)
    oidc_issuer: Mapped[str] = mapped_column(String(255))
    oidc_subject: Mapped[str] = mapped_column(String(255))
    display_name: Mapped[str] = mapped_column(String(120))
    role: Mapped[UserRole] = mapped_column(
        Enum(UserRole, name="user_role", native_enum=False, create_constraint=True, length=32),
    )
    # Sede del promotor, p. ej. "Puesto de salud El Tambo · Cauca". Null para otros roles.
    health_facility: Mapped[str | None] = mapped_column(String(120))
    is_active: Mapped[bool] = mapped_column(default=True, server_default=true())
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(),
    )
