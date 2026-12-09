"""Create clinical_reviews table for Specialist module (Sprint 2).

Revision ID: 0004
Revises: 0003
Create Date: 2026-12-09
"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


revision: str = "0004"
down_revision: Union[str, Sequence[str], None] = "0003"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.create_table(
        "clinical_reviews",
        sa.Column("id", sa.Uuid(), nullable=False),
        sa.Column("case_id", sa.Uuid(), nullable=False),
        sa.Column("reviewer_user_id", sa.Uuid(), nullable=False),
        sa.Column("final_label", sa.String(length=32), nullable=False),
        sa.Column("fitzpatrick_group", sa.String(length=32), nullable=False),
        sa.Column("outcome", sa.String(length=32), nullable=False),
        sa.Column("comment", sa.String(length=1000), nullable=True),
        sa.Column(
            "candidate_for_training",
            sa.Boolean(),
            server_default=sa.false(),
            nullable=False,
        ),
        sa.Column(
            "reviewed_at",
            sa.DateTime(timezone=True),
            server_default=sa.text("now()"),
            nullable=False,
        ),
        sa.CheckConstraint(
            "final_label IN ('MALIGNANT', 'BENIGN', 'NON_NEOPLASTIC')",
            name=op.f("ck_clinical_reviews_final_label"),
        ),
        sa.CheckConstraint(
            "fitzpatrick_group IN ('I_II', 'III_IV', 'V_VI')",
            name=op.f("ck_clinical_reviews_fitzpatrick_group"),
        ),
        sa.CheckConstraint(
            "outcome IN ('CONFIRMED', 'CORRECTED')",
            name=op.f("ck_clinical_reviews_review_outcome"),
        ),
        sa.ForeignKeyConstraint(
            ["case_id"],
            ["cases.id"],
            name=op.f("fk_clinical_reviews_case_id_cases"),
        ),
        sa.ForeignKeyConstraint(
            ["reviewer_user_id"],
            ["users.id"],
            name=op.f("fk_clinical_reviews_reviewer_user_id_users"),
        ),
        sa.PrimaryKeyConstraint("id", name=op.f("pk_clinical_reviews")),
        sa.UniqueConstraint("case_id", name=op.f("uq_clinical_reviews_case_id")),
    )
    op.create_index(
        op.f("ix_clinical_reviews_case_id"),
        "clinical_reviews",
        ["case_id"],
        unique=True,
    )
    op.create_index(
        op.f("ix_clinical_reviews_reviewer_user_id"),
        "clinical_reviews",
        ["reviewer_user_id"],
        unique=False,
    )


def downgrade() -> None:
    op.drop_index(op.f("ix_clinical_reviews_reviewer_user_id"), table_name="clinical_reviews")
    op.drop_index(op.f("ix_clinical_reviews_case_id"), table_name="clinical_reviews")
    op.drop_table("clinical_reviews")