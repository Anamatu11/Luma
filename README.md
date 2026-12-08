# LUMA

Apoyo al tamizaje de lesiones cutáneas con compuerta de equidad. Prototipo académico: no diagnostica.

| Carpeta | Contenido | Tecnología |
|---|---|---|
| android/ | App móvil; captura e inferencia aún son prototipos | Kotlin, Jetpack Compose |
| pipeline/ | Estructura de procesamiento pendiente de implementación | Python |
| ml/ | Contratos y configuración de modelos pendientes de implementación | MindSpore, ModelArts |
| gate/ | Umbrales definidos; métricas y decisión pendientes de implementación | Python |
| api/ | Health checks, JWT OIDC y API de casos | FastAPI, SQLAlchemy, PostgreSQL |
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

La sesión OIDC y el perfil validado se guardan cifrados con AES-GCM y una llave de AndroidKeyStore
en el directorio excluido de copias de seguridad. Se solicita `offline_access` para renovar tokens
cuando vuelve la conexión. La sesión se elimina después de cinco minutos sin interacción; las
llamadas protegidas al API siguen necesitando red. La cola de sincronización se implementa en el
Sprint 5.

El build `debug` apunta al Keycloak y API locales mediante `adb reverse`. Para generar un build
`release`, proporciona URLs HTTPS del entorno desplegado:

    .\gradlew.bat :app:assembleRelease -PlumaOidcIssuerUrl=https://<host>/realms/luma -PlumaApiBaseUrl=https://<host>/

## Base de datos (Docker)
    copy .env.example .env         (completar credenciales locales y DATABASE_URL)
    docker compose up -d postgres
    docker compose --profile auth up -d keycloak

PostgreSQL 16 queda en `127.0.0.1:5432` (contenedor `luma-postgres-dev`, volumen `luma-postgres-data`).
Keycloak queda en `127.0.0.1:8080` (realm de desarrollo `luma`; contenedor `luma-keycloak-dev`).
Define `KEYCLOAK_ADMIN_PASSWORD` en `.env` antes de levantarlo. El realm importado permite HTTP
solo para desarrollo; no debe desplegarse así en producción. Para probar Android en el emulador:

    adb reverse tcp:8080 tcp:8080
    adb reverse tcp:8000 tcp:8000

El cliente `luma-android` incluye el scope opcional `offline_access`. Si el realm `luma` ya existía
antes de este cambio, agrégalo una vez desde la consola: **Clients → luma-android → Client scopes →
Add client scope → offline_access → Optional**; Keycloak no vuelve a importar un realm existente.

## API
    cd api
    python -m venv .venv
    .venv\Scripts\activate      (Linux/Mac: source .venv/bin/activate)
    pip install -r requirements.txt
    alembic upgrade head        (crea o actualiza las tablas en PostgreSQL)
    uvicorn app.main:app --reload

Las rutas protegidas requieren un JWT OIDC válido y un usuario previamente habilitado en `users`.
El `.env.example` contiene el issuer, JWKS y audiencia del realm local. Crea la cuenta en el realm
`luma` desde la consola administrativa de Keycloak y habilítala en LUMA con el ID de usuario que
muestra Keycloak. Ejecuta este comando desde una terminal nueva en la raíz del repositorio:

    cd api
    python -m app.scripts.provision_user --subject "<KEYCLOAK_USER_ID>" --display-name "Promotor de prueba" --role HEALTH_WORKER --health-facility "Puesto de salud de prueba"

El endpoint `GET /api/v1/auth/me` devuelve la identidad y el rol autorizados por el servidor.
Android usa AppAuth con Authorization Code + PKCE para iniciar sesión, y F1.7 obtiene
`GET /api/v1/cases/mine` con ese token. La sesión del selector debug solo prueba pantallas y no
autoriza llamadas al API. `POST /api/v1/cases` recibe `case_json` como parte multipart; `signature_file`
es obligatorio cuando el consentimiento es por firma, y `image_file` es opcional hasta integrar
CameraX. Los archivos se guardan cifrados con AES-256-GCM; generar `STORAGE_ENCRYPTION_KEY` con:

    python -c "import base64,secrets; print(base64.urlsafe_b64encode(secrets.token_bytes(32)).decode())"

La clave es local y no se sube a Git. El endpoint `GET /api/v1/cases/mine` limita los resultados
al usuario autenticado; `GET /api/v1/cases/{id}/image` permite acceso al Promotor propietario o
al Especialista. El envío desde Android se habilitará después de integrar captura e inferencia
(F1.4/F1.5, Sprint 4), ya que el contrato exige los puntajes del modelo.

Para un cambio en las tablas: modificar `api/app/db/models/` y generar la migración con
`alembic revision --autogenerate -m "descripción"`; revisarla antes de aplicarla.

## Pruebas
Desde `android/`:
    .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug

Desde `api/` (con el entorno virtual y dependencias instalados):
    .venv\Scripts\python.exe -m pytest -q

## Orden de trabajo (Fase 1)
1. pipeline  2. ml (Modelo A)  3. gate  4. ml (Modelo B)  5. exportar e integrar en android
