# LUMA

Apoyo al tamizaje de lesiones cutáneas con compuerta de equidad. Prototipo académico: no diagnostica.

| Carpeta | Contenido | Tecnología |
|---|---|---|
| android/ | App móvil de los tres roles: Promotor, Especialista y Administrador | Kotlin, Jetpack Compose, MindSpore Lite |
| api/ | JWT OIDC, casos, revisión clínica y métricas por sede | FastAPI, SQLAlchemy, PostgreSQL |
| pipeline/ | Canalización de datos: auditoría, armonización a 3 clases y división por paciente | Python |
| ml/ | Entrenamiento, evaluación y exportación de los modelos A y B | MindSpore (Google Colab); ModelArts planeado |
| gate/ | Compuerta de equidad: sensibilidad por grupo Fitzpatrick (Wilson 95 %) y decisión | Python |
| infra/ | Keycloak local (en uso hoy) y configuración de Huawei Cloud (planeada) | Keycloak; ECS, OBS, RDS y ModelArts planeados |
| storage/ | Datos locales (fuera de Git) | |
| docs/ | Documentación | |
| web/ | Sin uso por ahora | |

## App Android
Abrir la carpeta `android/` en Android Studio (JDK 17 o superior, Gradle Wrapper 9.6.0, SDK 37.2).
En un equipo nuevo, abrir Android Studio una vez para que instale el SDK.

### Flujo del Promotor
- **Ingreso (F1.2, F1.3):** consentimiento y datos del caso en Room cifrado con SQLCipher. La firma
  se guarda como archivo AES-256-GCM con una llave de AndroidKeyStore. El nombre del paciente queda
  solo en el borrador local; nunca se envía ni entra en la cola de sincronización.
- **Captura (F1.4):** CameraX con chequeo de luz y enfoque; la foto se guarda cifrada.
- **Análisis (F1.5):** en el teléfono y sin internet. Primero un detector "piel / no piel"; si la
  foto no es de piel, se pide tomar otra. Después el clasificador da el resultado.
- **Resultado (F1.6):** A (posible lesión maligna), B (benigna o no neoplásica) o C (no
  concluyente), con los puntajes de las 3 clases.
- **Sincronización:** el caso queda en la cola local cifrada y WorkManager lo envía a la API cuando
  hay conexión y una sesión activa. Los reintentos no crean duplicados (el id del caso nace en el
  teléfono). Cada caso solo lo envía la cuenta que lo creó. La copia local de la foto y la firma se
  borra cuando el servidor confirma el caso.
- **Inicio (F1.1) y Mis casos (F1.7):** conexión, casos de hoy, pendientes de envío y el estado
  de cada caso ("En revisión" o "Validado por dermatólogo").

### Administración
- **Panel de equidad (F3.1):** cuántas lesiones malignas detecta el modelo por tono de piel
  (Fitzpatrick I‑II, III‑IV, V‑VI), la brecha entre grupos y el resultado de la Compuerta, en
  lenguaje sencillo. Lee `assets/equity_card.json`.
- **Puestos de Salud (F3.2):** casos recibidos, pendientes de revisión y validados por municipio
  del Cauca y por sede, con filtro de fechas y de municipio. No muestra datos personales; las
  personas únicas aparecen como "No disponible" hasta que exista un método anonimizado aprobado.
- **Versiones:** los modelos que usa la app (clasificador y detector de piel) y el historial de la
  Compuerta: qué versiones se aprobaron o bloquearon y por qué, con la detección por tono de piel y
  cómo se evaluó cada una. Lee las tarjetas de `assets/` y `assets/model_history.json`.
- **Usuarios:** lista de cuentas con búsqueda por nombre y filtro por rol; cambiar rol, Puesto de
  Salud (catálogo REPS del Cauca) o desactivar una cuenta, que pierde el acceso de inmediato. Un
  Administrador no puede desactivarse ni quitarse su propio rol. Las cuentas nuevas se siguen
  creando en Keycloak y habilitando en LUMA.

### Modelos empaquetados
`android/app/src/main/assets/` contiene el clasificador (`luma.ms` + `model_card.json`), el
detector de piel (`skin_detector.ms` + `skin_detector_card.json`) y la Tarjeta de Equidad
(`equity_card.json`). La app lee umbrales, orden de clases y estado de la Compuerta de las
tarjetas: solo usa un modelo `publishable`. Para actualizar un modelo, reemplazar su `.ms` y su
tarjeta conservando los nombres, y agregar la versión a `model_history.json` (ver `assets/README.md`).

La librería **MindSpore Lite 2.9.0** no está en el repositorio: cada integrante descarga el `.aar`
siguiendo [android/app/libs/README.md](android/app/libs/README.md). Sin ella, la app no compila.

El clasificador se ajustó con DDI (Stanford), un dataset solo para investigación no comercial. Este
repositorio no incluye imágenes ni listados de imágenes de ningún dataset.
Por eso luma.ms no se incluye en el repositorio. Sin ese archivo, la
app no puede analizar fotos.

### Variantes de compilación
| Variante | Uso |
|---|---|
| `debug` | Desarrollo y depuración. Entorno local por `adb reverse` y selector de perfiles de prueba. **No ejecuta el modelo**: MindSpore Lite 2.9.0 falla con la verificación JNI de las compilaciones depurables, y la app muestra un aviso en su lugar. |
| `qa` | Igual que `debug` (entorno local y misma pantalla de inicio), pero no depurable: **úsala para probar el modelo en el celular**. |
| `release` | Entorno desplegado con URLs HTTPS. Sin selector de perfiles de prueba. |

Instalar en un celular conectado por USB (con depuración USB activada):

    adb reverse tcp:8080 tcp:8080
    adb reverse tcp:8000 tcp:8000
    cd android
    .\gradlew.bat :app:installQa

`adb reverse` se pierde al desconectar el cable o reiniciar el PC: volver a ejecutarlo. Si el
celular tiene una versión firmada en otro equipo, Android rechaza la instalación
(`INSTALL_FAILED_UPDATE_INCOMPATIBLE`): desinstalarla primero con
`adb uninstall co.edu.fup.innovatech.luma` (se borran los datos locales de la app).

Para un build `release`, proporcionar las URLs HTTPS del entorno desplegado:

    .\gradlew.bat :app:assembleRelease -PlumaOidcIssuerUrl=https://<host>/realms/luma -PlumaApiBaseUrl=https://<host>/

La sesión OIDC y el perfil validado se guardan cifrados con AES-GCM en el directorio excluido de
copias de seguridad. Se solicita `offline_access` para renovar tokens cuando vuelve la conexión, y
la sesión se cierra después de cinco minutos sin interacción.

## Base de datos y Keycloak (Docker)
    copy .env.example .env         (completar credenciales locales)
    docker compose up -d postgres
    docker compose --profile auth up -d keycloak

En `.env`, `DATABASE_URL` debe llevar la misma contraseña que `POSTGRES_PASSWORD` (reemplazar
`<password>`). PostgreSQL 16 queda en `127.0.0.1:5432` (contenedor `luma-postgres-dev`) y Keycloak en
`127.0.0.1:8080` (realm `luma`, contenedor `luma-keycloak-dev`). El realm importado permite HTTP
solo para desarrollo; no debe desplegarse así en producción.

En un equipo nuevo, si Keycloak se cierra al arrancar con `AccessDeniedException`, el volumen
`luma-keycloak-data` quedó con dueño `root`. Corregirlo una vez desde PowerShell (en Git Bash la
ruta `/data` se convierte) y volver a levantarlo:

    docker run --rm -v luma-keycloak-data:/data alpine chown -R 1000:0 /data

El realm incluye los scopes por defecto del cliente `luma-android` y el scope opcional
`offline_access`. Keycloak no vuelve a importar un realm existente: si el realm `luma` se creó con
una versión anterior y el inicio de sesión responde "Invalid scopes", asignar en la consola
**Clients → luma-android → Client scopes** los scopes `basic`, `acr`, `web-origins`, `roles`,
`profile` y `email` como Default, y `offline_access` como Optional.

## API
    cd api
    python -m venv .venv
    .venv\Scripts\activate      (Linux/Mac: source .venv/bin/activate)
    pip install -r requirements.txt
    alembic upgrade head        (crea o actualiza las tablas en PostgreSQL)
    uvicorn app.main:app --reload

La terminal de `uvicorn` debe quedar abierta mientras se usa la app. Los archivos de los casos se
guardan cifrados con AES-256-GCM; generar `STORAGE_ENCRYPTION_KEY` (local, no se sube a Git) con:

    python -c "import base64,secrets; print(base64.urlsafe_b64encode(secrets.token_bytes(32)).decode())"

### Cuentas de prueba
No hay auto-registro. Keycloak solo verifica la identidad; el rol lo asigna LUMA en la tabla
`users` y la API lo toma siempre de ahí.

1. En la consola de Keycloak (`http://localhost:8080`, realm **luma**, no el realm master):
   **Users → Add user**, con correo y **Email verified** activado. En **Credentials**, asignar la
   contraseña con **Temporary** desactivado. Copiar el **ID** del usuario.
2. Habilitarla en LUMA desde `api/`:

       python -m app.scripts.provision_user --subject "<KEYCLOAK_USER_ID>" --display-name "Promotor de prueba" --role HEALTH_WORKER --health-facility "Puesto de salud de prueba"

   | Rol en la app | `--role` | `--health-facility` |
   |---|---|---|
   | Promotor | `HEALTH_WORKER` | Obligatorio |
   | Especialista | `CLINICAL_REVIEWER` | No |
   | Administrador | `ADMIN` | No |

Los perfiles "Probar …" de `debug` y `qa` solo prueban pantallas: no autorizan llamadas a la API y
sus casos nunca se envían.

### Endpoints
- `GET /api/v1/auth/me`: identidad y rol autorizados por el servidor.
- `POST /api/v1/cases`: multipart con `case_json`, `image_file` y `signature_file` (obligatorio si
  el consentimiento es por firma). Idempotente por el id del caso.
- `GET /api/v1/cases/mine`: casos del Promotor autenticado, con `suggested_action` y `reviewed_at`
  cuando el Especialista ya revisó (nunca el comentario clínico ni quién revisó). `GET /api/v1/cases/{id}/image`: solo
  el Promotor propietario o el Especialista.
- `/api/v1/reviews/*`: cola, detalle, revisión e historial del Especialista.
- `GET /api/v1/reviews/facility-summary`: conteos por sede, solo para el Administrador.
- `GET /api/v1/admin/users` y `PATCH /api/v1/admin/users/{id}`: cuentas de LUMA (sin la identidad
  OIDC) y cambio de rol, Puesto de Salud o estado, solo para el Administrador.

Si el caso no autoriza uso para investigación, la foto se borra en el servidor cuando el
Especialista termina la revisión.

Para un cambio en las tablas: modificar `api/app/db/models/` y generar la migración con
`alembic revision --autogenerate -m "descripción"`; revisarla antes de aplicarla.

## Pruebas
Desde `android/`:

    .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug

Desde `api/` (con el entorno virtual y dependencias instalados):

    .venv\Scripts\python.exe -m pytest -q

## Pendiente: despliegue en Huawei Cloud
Queda pendiente hasta tener acceso a los servicios de Huawei Cloud:
- API y Keycloak en **ECS**, base de datos en **RDS PostgreSQL** y archivos cifrados en **OBS**.
- Build `release` con las URLs HTTPS del entorno desplegado.
- Descarga del modelo aprobado desde la nube al iniciar la app (F1.1), para actualizarlo sin
  reinstalar. Mientras tanto, el modelo aprobado viaja dentro de la app.
- Corrida final de entrenamiento en **ModelArts**.

## Orden de trabajo de los modelos
1. pipeline  2. ml (Modelo A)  3. gate  4. ml (Modelo B)  5. exportar e integrar en android
