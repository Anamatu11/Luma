"""Registro de todos los modelos para que Alembic los detecte.

Cada integrante agrega aquí la importación de su modelo (p. ej. Laura: review.py).
"""

from app.db.models.case import Case, TimeUnit
from app.db.models.consent import ConsentEvidence
from app.db.models.review import ClinicalReview
from app.db.models.user import User

__all__ = ["Case", "ClinicalReview", "ConsentEvidence", "TimeUnit", "User"]