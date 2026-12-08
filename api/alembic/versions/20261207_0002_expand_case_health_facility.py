"""Expand case health facility length.

Revision ID: 0002
Revises: 0001
Create Date: 2026-12-07
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0002"
down_revision: Union[str, Sequence[str], None] = "0001"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.alter_column(
        "cases",
        "health_facility",
        existing_type=sa.String(length=120),
        type_=sa.String(length=250),
        existing_nullable=False,
    )


def downgrade() -> None:
    op.alter_column(
        "cases",
        "health_facility",
        existing_type=sa.String(length=250),
        type_=sa.String(length=120),
        existing_nullable=False,
    )
