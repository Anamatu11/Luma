# LUMA

Apoyo al tamizaje de lesiones cutáneas con compuerta de equidad. Prototipo académico: no diagnostica.

| Carpeta | Contenido | Tecnología |
|---|---|---|
| android/ | App móvil (captura, resultado, panel) | Kotlin, Jetpack Compose, MindSpore Lite |
| pipeline/ | Auditoría, armonización, división, preprocesamiento | Python, pandas |
| ml/ | Modelos A y B, evaluación, exportación | MindSpore, ModelArts |
| gate/ | Compuerta y tarjeta de equidad | scikit-learn, pandas, Plotly |
| api/ | API y sincronización | FastAPI, Pydantic, PostgreSQL |
| infra/ | Configuración de Huawei Cloud | ECS, OBS, RDS, ModelArts |
| storage/ | Datos locales (fuera de Git) | |
| docs/ | Documentación | |
| web/ | Sin uso por ahora | |

## App Android
Abrir la carpeta `android/` en Android Studio (JDK 17 o superior, Gradle 9.6.0, SDK 37).

## Base de datos (Docker)
    copy .env.example .env         (completar POSTGRES_PASSWORD y DATABASE_URL)
    docker compose up -d postgres

PostgreSQL 16 queda en `127.0.0.1:5432` (contenedor `luma-postgres-dev`, volumen `luma-postgres-data`).

## API
    cd api
    python -m venv .venv
    .venv\Scripts\activate      (Linux/Mac: source .venv/bin/activate)
    pip install -r requirements.txt
    uvicorn app.main:app --reload

## Orden de trabajo (Fase 1)
1. pipeline  2. ml (Modelo A)  3. gate  4. ml (Modelo B)  5. exportar e integrar en android
