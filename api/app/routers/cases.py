import logging
from typing import Annotated
from uuid import UUID

from fastapi import (
    APIRouter,
    Depends,
    File,
    Form,
    HTTPException,
    Query,
    Request,
    Response,
    UploadFile,
)
from fastapi.responses import JSONResponse, Response as FastAPIResponse
from fastapi.routing import APIRoute
from pydantic import ValidationError
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.auth import get_current_user, require_role
from app.core.config import Settings, get_settings
from app.core.storage import (
    EncryptedLocalStorage,
    StorageConfigurationError,
    StorageCorruptionError,
)
from app.db.models.case import Case
from app.db.models.review import ClinicalReview
from app.db.models.user import User, UserRole
from app.db.session import get_db
from app.schemas.case import CaseCreate, CaseSubmissionResponse, MyCaseResponse
from app.services.case_service import (
    IdempotencyConflict,
    ImageUpload,
    case_has_image,
    case_response_data,
    my_case_response_data,
    submit_case,
)

logger = logging.getLogger(__name__)
MAX_IMAGE_BYTES = 10 * 1024 * 1024
MAX_CASE_JSON_BYTES = 64 * 1024
MAX_REQUEST_BYTES = MAX_CASE_JSON_BYTES + 2 * MAX_IMAGE_BYTES + 64 * 1024
PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"
JPEG_SIGNATURE = b"\xff\xd8\xff"


class BoundedUploadRoute(APIRoute):
    def get_route_handler(self):
        original_handler = super().get_route_handler()

        async def handler(request: Request):
            if request.method == "POST":
                content_length = request.headers.get("content-length")
                if content_length is None:
                    return JSONResponse(
                        status_code=411,
                        content={"detail": "Content-Length es obligatorio para enviar un caso"},
                    )
                try:
                    if int(content_length) > MAX_REQUEST_BYTES:
                        return JSONResponse(
                            status_code=413,
                            content={"detail": "La solicitud excede el límite de tamaño"},
                        )
                except ValueError:
                    return JSONResponse(
                        status_code=400,
                        content={"detail": "Content-Length no válido"},
                    )
                await request.form(
                    max_files=2,
                    max_fields=1,
                    max_part_size=MAX_CASE_JSON_BYTES,
                )
            return await original_handler(request)

        return handler


router = APIRouter(
    prefix="/api/v1/cases",
    tags=["cases"],
    route_class=BoundedUploadRoute,
)


def parse_case_payload(case_json: str = Form(...)) -> CaseCreate:
    if len(case_json.encode("utf-8")) > MAX_CASE_JSON_BYTES:
        raise HTTPException(status_code=413, detail="Los datos del caso exceden el límite")
    try:
        return CaseCreate.model_validate_json(case_json)
    except (ValidationError, ValueError) as error:
        if isinstance(error, ValidationError):
            details = [
                {"loc": item["loc"], "msg": item["msg"], "type": item["type"]}
                for item in error.errors()
            ]
        else:
            details = "case_json debe contener JSON válido"
        raise HTTPException(status_code=422, detail=details) from error


def read_image_upload(file: UploadFile | None) -> ImageUpload | None:
    if file is None:
        return None
    content = file.file.read(MAX_IMAGE_BYTES + 1)
    file.file.close()
    if not content:
        raise HTTPException(status_code=422, detail="El archivo de imagen está vacío")
    if len(content) > MAX_IMAGE_BYTES:
        raise HTTPException(status_code=413, detail="La imagen excede el límite de 10 MB")
    if content.startswith(PNG_SIGNATURE):
        media_type = "image/png"
    elif content.startswith(JPEG_SIGNATURE):
        media_type = "image/jpeg"
    else:
        raise HTTPException(status_code=415, detail="Solo se admiten imágenes PNG o JPEG")
    return ImageUpload(content=content, media_type=media_type)


@router.post(
    "",
    response_model=CaseSubmissionResponse,
    status_code=201,
)
def create_case(
    response: Response,
    payload: Annotated[CaseCreate, Depends(parse_case_payload)],
    image_file: UploadFile | None = File(default=None),
    signature_file: UploadFile | None = File(default=None),
    user: User = Depends(require_role(UserRole.HEALTH_WORKER)),
    db: Session = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> CaseSubmissionResponse:
    image = read_image_upload(image_file)
    signature = read_image_upload(signature_file)
    if payload.consent_method.value == "SIGNATURE" and signature is None:
        raise HTTPException(status_code=422, detail="Se requiere la imagen de la firma")
    if payload.consent_method.value == "VERBAL_WITH_WITNESS" and signature is not None:
        raise HTTPException(
            status_code=422,
            detail="La aceptación verbal no debe incluir una imagen de firma",
        )

    storage = None
    if image is not None or signature is not None:
        try:
            storage = EncryptedLocalStorage.from_settings(settings)
        except StorageConfigurationError as error:
            raise HTTPException(
                status_code=503,
                detail="El almacenamiento cifrado no está configurado",
            ) from error

    try:
        case, created = submit_case(db, user, payload, image, signature, storage)
    except IdempotencyConflict as error:
        raise HTTPException(
            status_code=409,
            detail="El identificador del caso ya fue usado con otros datos",
        ) from error
    except OSError as error:
        logger.error("No se pudo guardar un archivo cifrado del caso")
        raise HTTPException(
            status_code=503,
            detail="No fue posible guardar los archivos del caso",
        ) from error

    if not created:
        response.status_code = 200
    return CaseSubmissionResponse(**case_response_data(case))


@router.get("/mine", response_model=list[MyCaseResponse])
def list_my_cases(
    user: Annotated[User, Depends(require_role(UserRole.HEALTH_WORKER))],
    db: Annotated[Session, Depends(get_db)],
    limit: int = Query(default=50, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
) -> list[MyCaseResponse]:
    rows = db.execute(
        select(Case, ClinicalReview)
        .outerjoin(ClinicalReview, ClinicalReview.case_id == Case.id)
        .where(Case.created_by_user_id == user.id)
        .order_by(Case.received_at.desc())
        .offset(offset)
        .limit(limit),
    ).all()
    return [MyCaseResponse(**my_case_response_data(case, review)) for case, review in rows]


@router.get("/{case_id}/image")
def get_case_image(
    case_id: UUID,
    user: Annotated[User, Depends(get_current_user)],
    db: Annotated[Session, Depends(get_db)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> FastAPIResponse:
    case = db.get(Case, case_id)
    if case is None:
        raise HTTPException(status_code=404, detail="Caso no encontrado")
    if user.role == UserRole.HEALTH_WORKER:
        if case.created_by_user_id != user.id:
            raise HTTPException(status_code=404, detail="Caso no encontrado")
    elif user.role != UserRole.CLINICAL_REVIEWER:
        raise HTTPException(status_code=403, detail="El rol no tiene acceso a esta imagen")
    if not case_has_image(case) or case.image_object_key is None:
        raise HTTPException(status_code=404, detail="La imagen no está disponible")

    try:
        storage = EncryptedLocalStorage.from_settings(settings)
        image_bytes = storage.get(case.image_object_key)
    except StorageConfigurationError as error:
        raise HTTPException(
            status_code=503,
            detail="El almacenamiento cifrado no está configurado",
        ) from error
    except FileNotFoundError as error:
        logger.error("Falta un archivo de imagen referenciado por un caso")
        raise HTTPException(status_code=503, detail="La imagen no está disponible") from error
    except StorageCorruptionError as error:
        logger.error("No se pudo verificar un archivo de imagen de caso")
        raise HTTPException(status_code=503, detail="La imagen no está disponible") from error

    return FastAPIResponse(
        content=image_bytes,
        media_type=case.image_media_type or "application/octet-stream",
        headers={"Cache-Control": "no-store"},
    )


__all__ = ["router"]
