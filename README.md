# LUMA

Apoyo al tamizaje de lesiones cutáneas con compuerta de equidad. Prototipo académico: no diagnostica.

| Carpeta | Contenido | Tecnología |
|---|---|---|
| android/ | App móvil; captura e inferencia aún son prototipos | Kotlin, Jetpack Compose |
| pipeline/ | Estructura de procesamiento pendiente de implementación | Python |
| ml/ | Contratos y configuración de modelos pendientes de implementación | MindSpore, ModelArts |
| gate/ | Umbrales definidos; métricas y decisión pendientes de implementación | Python |
| api/ | Health checks y modelos/migraciones; rutas de negocio pendientes | FastAPI, SQLAlchemy, PostgreSQL |
| infra/ | Configuración de Huawei Cloud | ECS, OBS, RDS, ModelArts |
| storage/ | Datos locales (fuera de Git) | |
| docs/ | Documentación | |
| web/ | Sin uso por ahora | |

## App Android
Abrir la carpeta `android/` en Android Studio (JDK 17 o superior, Gradle Wrapper 9.6.0, SDK 37.2).

El ingreso del Promotor guarda el consentimiento y los datos del caso localmente en Room cifrado
con SQLCipher. La firma se cifra como archivo AES-256-GCM protegido con AndroidKeyStore; la captura
y el almacenamiento de fotos se integrarán en el Sprint 4. El nombre se conserva solo en el borrador
local y se excluye del caso y de la cola de sincronización.

## Base de datos (Docker)
    copy .env.example .env         (completar POSTGRES_PASSWORD y DATABASE_URL)
    docker compose up -d postgres

PostgreSQL 16 queda en `127.0.0.1:5432` (contenedor `luma-postgres-dev`, volumen `luma-postgres-data`).

## API
    cd api
    python -m venv .venv
    .venv\Scripts\activate      (Linux/Mac: source .venv/bin/activate)
    pip install -r requirements.txt
    alembic upgrade head        (crea o actualiza las tablas en PostgreSQL)
    uvicorn app.main:app --reload

Para un cambio en las tablas: modificar `api/app/db/models/` y generar la migración con
`alembic revision --autogenerate -m "descripción"`; revisarla antes de aplicarla.

## Pruebas
Desde `android/`:
    .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug

Desde `api/` (con el entorno virtual y dependencias instalados):
    .venv\Scripts\python.exe -m pytest -q

## Orden de trabajo (Fase 1)
1. pipeline  2. ml (Modelo A)  3. gate  4. ml (Modelo B)  5. exportar e integrar en android
