"""Preserve case intake units and idempotency metadata.

Revision ID: 0003
Revises: 0002
Create Date: 2026-12-07
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0003"
down_revision: Union[str, Sequence[str], None] = "0002"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None

TIME_UNITS = "'DAYS', 'WEEKS', 'MONTHS', 'YEARS'"


def upgrade() -> None:
    op.drop_constraint(op.f("ck_cases_approx_age_range"), "cases", type_="check")
    op.alter_column(
        "cases",
        "approx_age",
        existing_type=sa.SmallInteger(),
        type_=sa.Integer(),
        existing_nullable=False,
    )
    op.add_column(
        "cases",
        sa.Column(
            "approx_age_unit",
            sa.String(length=32),
            server_default="YEARS",
            nullable=False,
        ),
    )
    op.add_column("cases", sa.Column("health_facility_code", sa.String(length=20), nullable=True))
    op.add_column("cases", sa.Column("evolution_amount", sa.SmallInteger(), nullable=True))
    op.add_column("cases", sa.Column("evolution_unit", sa.String(length=32), nullable=True))
    op.add_column("cases", sa.Column("image_media_type", sa.String(length=32), nullable=True))
    op.add_column("cases", sa.Column("request_fingerprint", sa.String(length=64), nullable=True))

    op.create_check_constraint(
        op.f("ck_cases_approx_age_range"),
        "cases",
        "approx_age BETWEEN 0 AND 40150",
    )
    op.create_check_constraint(
        op.f("ck_cases_age_unit"),
        "cases",
        f"approx_age_unit IN ({TIME_UNITS})",
    )
    op.create_check_constraint(
        op.f("ck_cases_evolution_unit"),
        "cases",
        f"evolution_unit IS NULL OR evolution_unit IN ({TIME_UNITS})",
    )
    op.create_check_constraint(
        op.f("ck_cases_evolution_duration_pair"),
        "cases",
        "(evolution_amount IS NULL AND evolution_unit IS NULL) OR "
        "(evolution_amount IS NOT NULL AND evolution_unit IS NOT NULL)",
    )
    op.create_check_constraint(
        op.f("ck_cases_evolution_duration_range"),
        "cases",
        "evolution_amount BETWEEN 1 AND 9999 OR evolution_amount IS NULL",
    )


def downgrade() -> None:
    op.drop_constraint(op.f("ck_cases_evolution_duration_range"), "cases", type_="check")
    op.drop_constraint(op.f("ck_cases_evolution_duration_pair"), "cases", type_="check")
    op.drop_constraint(op.f("ck_cases_evolution_unit"), "cases", type_="check")
    op.drop_constraint(op.f("ck_cases_age_unit"), "cases", type_="check")
    op.drop_constraint(op.f("ck_cases_approx_age_range"), "cases", type_="check")
    op.drop_column("cases", "request_fingerprint")
    op.drop_column("cases", "image_media_type")
    op.drop_column("cases", "evolution_unit")
    op.drop_column("cases", "evolution_amount")
    op.drop_column("cases", "health_facility_code")
    op.drop_column("cases", "approx_age_unit")
    op.alter_column(
        "cases",
        "approx_age",
        existing_type=sa.Integer(),
        type_=sa.SmallInteger(),
        existing_nullable=False,
    )
    op.create_check_constraint(
        op.f("ck_cases_approx_age_range"),
        "cases",
        "approx_age BETWEEN 0 AND 110",
    )
