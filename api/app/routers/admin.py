from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session

from app.core.auth import require_role
from app.db.models.user import User, UserRole
from app.db.session import get_db
from app.schemas.admin import AdminUserResponse, AdminUserUpdate
from app.services.admin_service import (
    MissingHealthFacilityError,
    SelfLockoutError,
    UserNotFoundError,
    list_users,
    update_user,
)

router = APIRouter(prefix="/api/v1/admin", tags=["admin"])

AdminUser = Annotated[User, Depends(require_role(UserRole.ADMIN))]


@router.get("/users", response_model=list[AdminUserResponse])
def get_users(
    _admin: AdminUser,
    db: Annotated[Session, Depends(get_db)],
) -> list[AdminUserResponse]:
    """Cuentas habilitadas en LUMA. Crear la identidad sigue siendo tarea de Keycloak."""
    return [AdminUserResponse.model_validate(user) for user in list_users(db)]


@router.patch("/users/{user_id}", response_model=AdminUserResponse)
def patch_user(
    user_id: UUID,
    changes: AdminUserUpdate,
    admin: AdminUser,
    db: Annotated[Session, Depends(get_db)],
) -> AdminUserResponse:
    try:
        user = update_user(db, admin, user_id, changes)
    except UserNotFoundError as error:
        raise HTTPException(status_code=404, detail="La cuenta no existe") from error
    except SelfLockoutError as error:
        raise HTTPException(
            status_code=409,
            detail="No puedes desactivar tu cuenta ni quitarte el rol de Administrador",
        ) from error
    except MissingHealthFacilityError as error:
        raise HTTPException(
            status_code=422,
            detail="Un Promotor debe tener un Puesto de Salud",
        ) from error
    return AdminUserResponse.model_validate(user)


__all__ = ["router"]
