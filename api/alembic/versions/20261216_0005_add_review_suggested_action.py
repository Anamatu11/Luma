"""Add suggested_action to clinical_reviews (acción sugerida al Promotor).

Nullable: las revisiones anteriores no tenían acción sugerida; las nuevas la exigen en la API.

Revision ID: 0005
Revises: 0004
Create Date: 2026-12-16
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0005"
down_revision: Union[str, Sequence[str], None] = "0004"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column(
        "clinical_reviews",
        sa.Column("suggested_action", sa.String(length=32), nullable=True),
    )
    op.create_check_constraint(
        op.f("ck_clinical_reviews_suggested_action"),
        "clinical_reviews",
        "suggested_action IN ('PRIORITY_MEDICAL_EVALUATION', "
        "'NON_URGENT_MEDICAL_EVALUATION', 'NO_CONSULTATION_NEEDED')",
    )


def downgrade() -> None:
    op.drop_constraint(
        op.f("ck_clinical_reviews_suggested_action"), "clinical_reviews", type_="check",
    )
    op.drop_column("clinical_reviews", "suggested_action")
