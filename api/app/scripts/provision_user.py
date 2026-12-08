import argparse

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.config import get_settings
from app.db.models.user import User, UserRole
from app.db.session import get_engine


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Habilita en LUMA una identidad OIDC existente de Keycloak.",
    )
    parser.add_argument("--subject", required=True, help="ID de usuario mostrado por Keycloak")
    parser.add_argument("--display-name", required=True)
    parser.add_argument("--role", required=True, choices=[role.value for role in UserRole])
    parser.add_argument("--health-facility")
    args = parser.parse_args()

    issuer = get_settings().oidc_issuer_url
    if not issuer:
        parser.error("Definir OIDC_ISSUER_URL en .env antes de aprovisionar usuarios")

    with Session(get_engine()) as db:
        existing = db.scalar(
            select(User).where(
                User.oidc_issuer == issuer,
                User.oidc_subject == args.subject,
            ),
        )
        if existing is not None:
            parser.error("La identidad OIDC ya está registrada en LUMA")

        db.add(
            User(
                oidc_issuer=issuer,
                oidc_subject=args.subject,
                display_name=args.display_name,
                role=UserRole(args.role),
                health_facility=args.health_facility,
            ),
        )
        db.commit()
    print("Usuario habilitado en LUMA.")


if __name__ == "__main__":
    main()
