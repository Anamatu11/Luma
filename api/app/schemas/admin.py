from datetime import datetime
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field

from app.db.models.user import UserRole


class AdminUserResponse(BaseModel):
    """Cuenta de LUMA vista por el Administrador. No expone la identidad OIDC."""

    model_config = ConfigDict(from_attributes=True)

    id: UUID
    display_name: str
    role: UserRole
    health_facility: str | None
    is_active: bool
    created_at: datetime


class AdminUserUpdate(BaseModel):
    """Cambios permitidos sobre una cuenta. Solo se aplican los campos enviados."""

    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)

    role: UserRole | None = None
    health_facility: str | None = Field(default=None, max_length=120)
    is_active: bool | None = None
