"""Add consent_signer to cases (persona o representante legal).

Nullable: los casos con texto de consentimiento anterior a v5 no lo registraban.

Revision ID: 0006
Revises: 0005
Create Date: 2026-12-16
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0006"
down_revision: Union[str, Sequence[str], None] = "0005"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column("cases", sa.Column("consent_signer", sa.String(length=32), nullable=True))
    op.create_check_constraint(
        op.f("ck_cases_consent_signer"),
        "cases",
        "consent_signer IN ('SELF', 'LEGAL_REPRESENTATIVE')",
    )


def downgrade() -> None:
    op.drop_constraint(op.f("ck_cases_consent_signer"), "cases", type_="check")
    op.drop_column("cases", "consent_signer")
