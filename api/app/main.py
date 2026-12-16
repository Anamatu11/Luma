import logging

from fastapi import FastAPI
from fastapi.responses import JSONResponse

from app.db.session import check_database
from app.routers.admin import router as admin_router
from app.routers.auth import router as auth_router
from app.routers.cases import router as cases_router
from app.routers.reviews import router as reviews_router

logger = logging.getLogger(__name__)

app = FastAPI(title="LUMA API", version="0.1.0")
app.include_router(auth_router)
app.include_router(cases_router)
app.include_router(reviews_router)
app.include_router(admin_router)


@app.get("/health")
def health() -> dict[str, str]:
    """La API está viva (no depende de la base de datos)."""
    return {"status": "ok"}


@app.get("/health/db")
def health_db() -> JSONResponse:
    """La API puede consultar PostgreSQL."""
    try:
        check_database()
    except Exception as error:
        # No registrar detalles que puedan incluir la cadena de conexión.
        logger.error(
            "Fallo al conectar con la base de datos (%s)",
            type(error).__name__,
        )
        return JSONResponse(status_code=503, content={"database": "unavailable"})
    return JSONResponse(content={"database": "ok"})
