from typing import Annotated

from fastapi import APIRouter, Depends

from app.core.auth import get_current_user
from app.db.models.user import User
from app.schemas.auth import AuthenticatedUserResponse

router = APIRouter(prefix="/api/v1/auth", tags=["auth"])


@router.get("/me", response_model=AuthenticatedUserResponse)
def current_user(
    user: Annotated[User, Depends(get_current_user)],
) -> AuthenticatedUserResponse:
    return AuthenticatedUserResponse(
        id=user.id,
        display_name=user.display_name,
        role=user.role,
    )
