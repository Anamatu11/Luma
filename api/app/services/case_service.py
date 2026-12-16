import hashlib
import json
import logging
import uuid
from dataclasses import dataclass

from sqlalchemy.exc import IntegrityError, SQLAlchemyError
from sqlalchemy.orm import Session

from app.core.storage import EncryptedLocalStorage
from app.db.models.case import Case, CaseStatus
from app.db.models.consent import ConsentEvidence
from app.db.models.review import ClinicalReview
from app.db.models.user import User
from app.schemas.case import CaseCreate

logger = logging.getLogger(__name__)


@dataclass(frozen=True)
class ImageUpload:
    content: bytes
    media_type: str


class IdempotencyConflict(Exception):
    pass


def request_fingerprint(
    payload: CaseCreate,
    image: ImageUpload | None,
    signature: ImageUpload | None,
) -> str:
    digest = hashlib.sha256()
    digest.update(
        json.dumps(
            # Sin consent_signer cuando no se envía, para que los reintentos de casos
            # anteriores a ese campo conserven la misma huella de idempotencia.
            payload.model_dump(
                mode="json",
                exclude={"consent_signer"} if payload.consent_signer is None else None,
            ),
            sort_keys=True,
            separators=(",", ":"),
        ).encode("utf-8"),
    )
    for label, upload in ((b"image", image), (b"signature", signature)):
        digest.update(b"\0" + label + b"\0")
        if upload is not None:
            digest.update(upload.media_type.encode("ascii"))
            digest.update(b"\0")
            digest.update(upload.content)
    return digest.hexdigest()


def _delete_objects(storage: EncryptedLocalStorage, object_keys: list[str]) -> None:
    for object_key in object_keys:
        try:
            storage.delete(object_key)
        except OSError:
            logger.error("No se pudo limpiar un archivo temporal de caso")


def submit_case(
    db: Session,
    user: User,
    payload: CaseCreate,
    image: ImageUpload | None,
    signature: ImageUpload | None,
    storage: EncryptedLocalStorage | None,
) -> tuple[Case, bool]:
    fingerprint = request_fingerprint(payload, image, signature)
    existing = db.get(Case, payload.id)
    if existing is not None:
        if (
            existing.created_by_user_id == user.id
            and existing.request_fingerprint == fingerprint
        ):
            return existing, False
        raise IdempotencyConflict

    object_keys: list[str] = []
    image_object_key = None
    signature_object_key = None

    try:
        if image is not None:
            if storage is None:
                raise ValueError("El almacenamiento debe estar disponible para imágenes")
            image_object_key = f"cases/{payload.id}/image-{uuid.uuid4().hex}.luma"
            storage.put(image_object_key, image.content)
            object_keys.append(image_object_key)
        if signature is not None:
            if storage is None:
                raise ValueError("El almacenamiento debe estar disponible para firmas")
            signature_object_key = f"consent/{payload.id}/signature-{uuid.uuid4().hex}.luma"
            storage.put(signature_object_key, signature.content)
            object_keys.append(signature_object_key)
    except OSError:
        if storage is not None:
            _delete_objects(storage, object_keys)
        raise

    case = Case(
        id=payload.id,
        created_by_user_id=user.id,
        health_facility=payload.health_facility,
        health_facility_code=payload.health_facility_code,
        body_zone=payload.body_zone,
        evolution=payload.evolution,
        evolution_amount=payload.evolution_amount,
        evolution_unit=payload.evolution_unit,
        approx_age=payload.approx_age,
        approx_age_unit=payload.approx_age_unit,
        sex=payload.sex,
        consent_analysis=payload.consent_analysis,
        consent_research=payload.consent_research,
        consent_method=payload.consent_method,
        consent_signer=payload.consent_signer,
        predicted_class=payload.predicted_class,
        score_malignant=payload.score_malignant,
        score_benign=payload.score_benign,
        score_non_neoplastic=payload.score_non_neoplastic,
        model_version=payload.model_version,
        image_object_key=image_object_key,
        image_media_type=image.media_type if image else None,
        request_fingerprint=fingerprint,
        status=CaseStatus.SUBMITTED,
        captured_at=payload.captured_at,
    )
    evidence = ConsentEvidence(
        case_id=payload.id,
        consent_text_version=payload.consent_text_version,
        signature_object_key=signature_object_key,
        witness_name=payload.witness_name,
        recorded_at=payload.consent_recorded_at,
    )
    db.add_all((case, evidence))

    try:
        db.commit()
    except IntegrityError:
        db.rollback()
        if storage is not None:
            _delete_objects(storage, object_keys)
        existing = db.get(Case, payload.id)
        if (
            existing is not None
            and existing.created_by_user_id == user.id
            and existing.request_fingerprint == fingerprint
        ):
            return existing, False
        if existing is not None:
            raise IdempotencyConflict
        raise
    except SQLAlchemyError:
        db.rollback()
        if storage is not None:
            _delete_objects(storage, object_keys)
        raise
    db.refresh(case)
    return case, True


def case_has_image(case: Case) -> bool:
    return case.image_object_key is not None and case.image_deleted_at is None


def case_response_data(case: Case) -> dict[str, object]:
    return {
        "id": case.id,
        "status": case.status,
        "received_at": case.received_at,
        "image_available": case_has_image(case),
    }


def my_case_response_data(case: Case, review: ClinicalReview | None = None) -> dict[str, object]:
    """Caso del Promotor; de la revisión solo expone la acción sugerida y la fecha."""
    return {
        "suggested_action": review.suggested_action if review is not None else None,
        "reviewed_at": review.reviewed_at if review is not None else None,
        "id": case.id,
        "health_facility": case.health_facility,
        "health_facility_code": case.health_facility_code,
        "body_zone": case.body_zone,
        "evolution": case.evolution,
        "evolution_amount": case.evolution_amount,
        "evolution_unit": case.evolution_unit,
        "approx_age": case.approx_age,
        "approx_age_unit": case.approx_age_unit,
        "sex": case.sex,
        "predicted_class": case.predicted_class,
        "status": case.status,
        "captured_at": case.captured_at,
        "received_at": case.received_at,
        "image_available": case_has_image(case),
    }
