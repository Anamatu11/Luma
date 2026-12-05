import logging

from fastapi import FastAPI
from fastapi.responses import JSONResponse

from app.db.session import check_database

logger = logging.getLogger(__name__)

app = FastAPI(title="LUMA API", version="0.1.0")


@app.get("/health")
def health() -> dict[str, str]:
    """La API está viva (no depende de la base de datos)."""
    return {"status": "ok"}


@app.get("/health/db")
def health_db() -> JSONResponse:
    """La API puede consultar PostgreSQL."""
    try:
        check_database()
    except Exception:
        # No se expone el detalle (puede contener la cadena de conexión).
        logger.exception("Fallo al conectar con la base de datos")
        return JSONResponse(status_code=503, content={"database": "unavailable"})
    return JSONResponse(content={"database": "ok"})
