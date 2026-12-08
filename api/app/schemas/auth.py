import uuid

from pydantic import BaseModel

from app.db.models.user import UserRole


class AuthenticatedUserResponse(BaseModel):
    id: uuid.UUID
    display_name: str
    role: UserRole
