from uuid import UUID

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.db.models.user import User, UserRole
from app.schemas.admin import AdminUserUpdate

ROLE_ORDER = {UserRole.ADMIN: 0, UserRole.CLINICAL_REVIEWER: 1, UserRole.HEALTH_WORKER: 2}


class UserNotFoundError(Exception):
    pass


class SelfLockoutError(Exception):
    """Un Administrador intentó desactivarse o quitarse su propio rol."""


class MissingHealthFacilityError(Exception):
    """Un Promotor debe tener un Puesto de Salud."""


def list_users(db: Session) -> list[User]:
    users = db.scalars(select(User)).all()
    return sorted(users, key=lambda user: (ROLE_ORDER[user.role], user.display_name.casefold()))


def update_user(db: Session, actor: User, user_id: UUID, changes: AdminUserUpdate) -> User:
    target = db.get(User, user_id)
    if target is None:
        raise UserNotFoundError

    sent = changes.model_fields_set
    new_role = changes.role if "role" in sent and changes.role is not None else target.role
    new_active = changes.is_active if "is_active" in sent and changes.is_active is not None else target.is_active
    new_facility = (changes.health_facility or None) if "health_facility" in sent else target.health_facility

    if target.id == actor.id and (not new_active or new_role != UserRole.ADMIN):
        raise SelfLockoutError

    if new_role == UserRole.HEALTH_WORKER:
        if not new_facility:
            raise MissingHealthFacilityError
    else:
        # La sede solo aplica al Promotor.
        new_facility = None

    target.role = new_role
    target.is_active = new_active
    target.health_facility = new_facility
    db.commit()
    db.refresh(target)
    return target
