# Plan Maestro de Sprints (Actualizado) — LUMA

> [!IMPORTANT]
> **División oficial actualizada:** **Ana María Tulande** es responsable de la infraestructura en **Docker** (PostgreSQL + Keycloak), la base compartida, el **Módulo Promotor (`F1.1–F1.7`)** y los módulos de **Administración**: Panel de Equidad (`F3.1`) y Puestos de Salud (`F3.2`, Sprint 5A). **Laura** mantiene la responsabilidad del **Módulo Especialista (`F2.1–F2.4`)** de punta a punta (dominio, pantallas en Android, tabla `clinical_reviews`, endpoints `/api/v1/reviews/*` y validación de permisos del rol `CLINICAL_REVIEWER`). **Yefry** desarrolla y evalúa los modelos **A y B**, la canalización y la Compuerta, y entrega los artefactos `.ms` aprobados y sus métricas para que Ana los integre en Administración.

---

## 1. Ajustes Clave que Garantizan Cero Bloqueos en el Proceso

| # | Riesgo prevenido | Cómo lo resuelve este plan |
| :--- | :--- | :--- |
| **1** | **Responsabilidad única sobre Docker y base compartida** | Como **Ana María ya adelantó Docker**, ella sube e integra `docker-compose.yml` (PostgreSQL + Keycloak) y la conexión base `api/app/db/` en `develop`. Laura solo consume esa base lista para enchufar su modelo `clinical_reviews` y sus endpoints sin duplicar configuración. |
| **2** | **Emulador Android sin bloqueo durante el desarrollo** | En **Sprint 0**, `src/main` mantiene el fallo cerrado estricto sin sesión, pero en **`src/debug`** (excluido del APK de producción) se habilita una sesión de desarrollo para que Ana pruebe *Promotor* y Laura pruebe *Especialista* desde el Sprint 1, sin depender del login real que se integra en Sprint 2 para probar las pantallas. |
| **3** | **Sin doble base de datos innecesaria para Especialista** | `Room + SQLCipher` en el teléfono lo implementa **Ana María** para los borradores de ingreso y la cola *offline* del Promotor. **Laura** no pierde tiempo creando bases locales en Android para el Especialista, porque el Especialista consulta casos multi-municipio desde FastAPI + PostgreSQL. |
| **4** | **Contrato completo de Caso desde el inicio (con imagen y OBS)** | Desde **Sprint 0/2**, los casos subidos a FastAPI incluyen la referencia de imagen (`storage/` local en Docker/dev y **Huawei Cloud OBS** en producción, nunca `BYTEA` en PostgreSQL) y los puntajes de las 3 clases (incluso cuando es `Inconclusive`), para que en `F2.2` Laura pueda mostrar la foto y las barras sin rehacer tablas después. |
| **5** | **Keycloak compatible con Modo *Offline-First* y Emulador** | En **Sprint 2**, Ana configura Keycloak local y el login mínimo AppAuth/PKCE, usando `adb reverse` (`localhost:8080` y `localhost:8000`) para conservar el mismo `issuer`. En **Sprint 3** añade `offline_access` y persistencia cifrada de sesión para el modo sin internet. |
| **6** | **Cifrado Android sin librerías deprecadas** | Para el almacenamiento local del Promotor se usa `net.zetetic:sqlcipher-android` (Room) y `AES-256-GCM` nativo con `AndroidKeyStore` en `context.noBackupFilesDir/cases/` (evitando `androidx.security:security-crypto`, deprecada). |
| **7** | **Idempotencia en sincronización rural** | El `UUID` del caso nace en el teléfono; `POST /api/v1/cases` verifica idempotencia por `case_id` para cumplir **≥ 99 % sin duplicados** aunque falle la señal a mitad del envío. |
| **8** | **Integración completa con IA y Panel de Equidad (`F3.1`)** | **Yefry** desarrolla los modelos A/B y entrega sus resultados y métricas de Compuerta; **Ana** implementa el Panel de Equidad `F3.1` y los conecta sin exponer datos personales. |
| **9** | **Administración territorial sin exponer datos personales (`F3.2`)** | **Ana María Tulande** desarrolla el módulo administrativo con métricas agregadas por municipio y Puesto de Salud. Los casos no se presentan como personas únicas; la cifra de personas impactadas requiere una definición y un método de conteo anonimizado aprobados. |

---

## 2. Propiedad de Carpetas y Orden de Integración en Git

```mermaid
flowchart LR
    A["1. Ana sube base compartida (Navegacion / Docker / DB base) a develop"] --> B["2. Laura ejecuta git fetch && git merge origin/develop en dev_laura"]
    B --> C1["dev_ana: Docker + Room + Promotor (F1) + Admin/Panel (F3.1) + Puestos (F3.2)"]
    B --> C2["dev_laura: Especialista (F2) + models/review.py + routers/reviews.py"]
    B --> C3["dev_yefry: Modelos A/B + pipeline/ + ml/ (.ms) + gate/"]
    C1 & C2 & C3 --> D["3. Integración limpia hacia develop sin pisar archivos"]
```

### Regla de avance en paralelo

- Los sprints tienen entregables por responsable. Cada persona puede iniciar el siguiente sprint cuando su propio DoD y sus dependencias directas estén cumplidos; no necesita esperar a que termine todo el carril de otra persona.
- El avance individual y el del equipo se reportan por separado. Ana puede tener su Sprint 1 listo mientras el Sprint 1 global sigue en progreso por entregables pendientes de Laura o Yefry.
- Ana puede avanzar con la API de casos de Sprint 2 en `dev_ana` mientras Laura termina F2.1/F2.2 en `dev_laura`. Laura puede trabajar con estados vacíos y de servicio no conectado, sin inventar casos; conectará sus pantallas cuando el contrato/API esté integrado.
- Solo bloquean el trabajo las dependencias técnicas explícitas (por ejemplo, migración/base compartida antes de conectar endpoints). Los cambios de archivos compartidos se integran por PR según la regla de abajo; no deben impedir el desarrollo paralelo en archivos propios.

- **Archivos exclusivos de Ana María (`dev_ana`):**
  - Infraestructura y base: `docker-compose.yml`, `infra/`, `api/app/db/base.py`, `api/app/db/session.py`, `api/app/db/models/user.py`, `api/app/db/models/case.py`, `api/app/core/auth.py`.
  - Promotor (Android + API): `ui/capture/`, `ui/result/`, `ui/cases/`, `data/local/`, `sync/`, `api/app/schemas/case.py`, `api/app/routers/cases.py`.
  - Administración (Panel F3.1 y Puestos F3.2): `ui/panel/`, `ui/admin/` y los endpoints/esquemas agregados de administración, restringidos al rol `ADMIN`.
- **Archivos exclusivos de Laura (`dev_laura`):**
  - Especialista en Android: `domain/model/CaseStatus.kt`, `domain/model/ClinicalReview.kt`, `data/remote/review/`, `ui/review/` (`F2.1`, `F2.2`, `F2.3`, `F2.4`) y `test/.../ClinicalReviewTest.kt`.
  - Especialista en FastAPI: `api/app/schemas/review.py`, `api/app/db/models/review.py`, `api/app/services/review_service.py`, `api/app/routers/reviews.py` y `api/tests/test_review_*.py`.
- **Archivos exclusivos de Yefry (`dev_yefry`):**
  - Modelos A/B y Compuerta: `pipeline/`, `ml/`, `gate/`, exportaciones MindSpore Lite `.ms` y métricas/evaluaciones de los modelos.
- **Regla para archivos compartidos ([libs.versions.toml](../../android/gradle/libs.versions.toml), [build.gradle.kts](../../android/app/build.gradle.kts), [LumaNavHost.kt](../../android/app/src/main/java/co/edu/fup/innovatech/luma/ui/LumaNavHost.kt), [main.py](../../api/app/main.py), [requirements.txt](../../api/requirements.txt)):**
  - Ana integra primero los cambios de base/dependencias en `develop`; enseguida Laura actualiza `dev_laura` desde `develop` y conecta su ruta o router. Nunca editan esos archivos al mismo tiempo.

---

## 3. Tabla Maestra de Sprints Corregida

| Sprint | Ana María Tulande — Docker, Base, Promotor y Administración (`F1` / `F3.1` / `F3.2`) | Laura — Módulo Especialista (`F2`) | Yefry — Modelos A/B, IA y Compuerta | Criterio de Terminado (DoD) |
| :--- | :--- | :--- | :--- | :--- |
| **Sprint 0**<br>*Contratos y Base Segura* | Integrar navegación por roles y Docker inicial en `main`; actualizar [SkinCase.kt](../../android/app/src/main/java/co/edu/fup/innovatech/luma/domain/model/SkinCase.kt) y [Classification.kt](../../android/app/src/main/java/co/edu/fup/innovatech/luma/domain/model/Classification.kt) (con puntajes en `Inconclusive`); dejar `F1.1` vacío honesto y sesión de prueba solo en `src/debug`. | Definir estados del caso (`CaseStatus`, `FitzpatrickGroup`), dominio `ClinicalReview`, repositorio `ClinicalReviewRepository`, esquemas `api/app/schemas/review.py`, [sprint0_contratos.md](../../docs/requisitos/sprint0_contratos.md), [base_datos.md](../../docs/arquitectura/base_datos.md) y tests unitarios *(ya listo en `dev_laura`)*. | Definir umbrales en `gate/thresholds.yaml` y formato JSON de la Tarjeta de Equidad y entrada $224\times224$ de MindSpore Lite. | Contratos acordados; tests unitarios de dominio y esquemas en verde; `debug` permite probar cada rol sin bloquear pantallas. |
| **Sprint 1**<br>*Persistencia Móvil, Docker DB y Vistas Base* | Integrar `docker-compose.yml` con PostgreSQL y conexión base `api/app/db/` (`users` y `cases`); en Android crear `Room + SQLCipher`, cifrado `AES-GCM` de fotos y pantallas `F1.2` (Consentimiento) y `F1.3` (Datos del caso). | Construir en Jetpack Compose las pantallas del Especialista **`F2.1` (Cola de revisión con filtros de sede, clase y Fitzpatrick)** y **`F2.2` (Detalle del caso con zoom, metadatos y formulario validado)** con `ViewModel` y estados explícitos vacíos / servicio no conectado (sin casos ficticios). | Implementar `pipeline/` (auditoría, armonización a 3 clases y split por paciente) y `gate/` (`metrics.py` Wilson 95 % + `decision.py`). | Promotor guarda casos cifrados en Room; contenedor PostgreSQL de Ana levanta limpio; pantallas `F2.1` y `F2.2` de Laura renderizan y validan formulario. |
| **Sprint 2**<br>*API FastAPI, PostgreSQL y F1.7 Conectados* | Proteger la API con JWT OIDC; crear `POST /api/v1/cases` (idempotente, evidencia y archivos cifrados), `GET /api/v1/cases/mine` y `GET /api/v1/auth/me`. Configurar Keycloak local y el login mínimo AppAuth/PKCE; conectar `F1.7` a la lista autenticada con estados de carga, error, vacío y datos. El envío desde Android espera cámara e inferencia de Sprint 4. | Crear modelo SQLAlchemy `ClinicalReviewRecord` (`clinical_reviews`), servicio y endpoints `GET /reviews/queue`, `GET /reviews/cases/{id}`, `POST /reviews/cases/{id}` y `GET /reviews/history`; conectar `F2.1` y `F2.2` en Android con `Retrofit`. | Entrenar **Modelo A** (línea base) en MindSpore/ModelArts y generar su primera evaluación con `gate/`. | `F1.7` consulta casos reales del usuario autenticado; API probada con JWT firmado y límites de propiedad; la sesión debug no autoriza requests. |
| **Sprint 3**<br>*Sesión OIDC Persistente y Modo Offline* | Extender Keycloak con `offline_access`, persistencia local cifrada de sesión y renovación de tokens. Mantener el selector debug aislado de toda llamada autenticada. | Probar flujo OIDC con cuenta de desarrollo **Especialista**, verificar mapeo `(issuer, sub) -> reviewer_user_id` en los endpoints de revisión y escribir pruebas automáticas de seguridad (`401`, `403` si un Promotor intenta revisar, `409` en doble revisión). | Entrenar **Modelo B** (pérdida ponderada clase×grupo), calibrar umbral $\tau$ y exportar `.ms` cuantizado INT8 con MindSpore Lite. | PKCE probado con `adb reverse`; Especialista autenticado revisa casos; la sesión del Promotor se renueva de forma segura y queda disponible según el modo offline. |
| **Sprint 4**<br>*Cámara, MindSpore Lite y Cierre Especialista* | Completar captura guiada `F1.4` (`CameraX` + chequeo de enfoque/luz), integrar AAR + archivo `.ms` en [SkinClassifier.kt](../../android/app/src/main/java/co/edu/fup/innovatech/luma/ml/SkinClassifier.kt) (`F1.5`) y las 3 variantes de `F1.6` (*Resultado A/B/C*); verificar propiedad del caso en API. | Construir en Jetpack Compose **`F2.3` (Confirmación de revisión con contador de cola y "Siguiente caso")** y **`F2.4` (Historial de Revisados con insignias `Confirmó` vs `Corregido`)**, dejando cerradas las 4 pantallas del Especialista y sus tests de integración. | Validar caída por cuantización INT8 ≤ 2 pp y entregar modelo `.ms` aprobado por la Compuerta + Tarjeta de Equidad JSON/PDF. | Inferencia local en móvil < 2 s sin internet; flujo completo de Especialista (`F2.1 → F2.2 → F2.3 → F2.4`) terminado al 100 %. |
| **Sprint 5**<br>*Sincronización e Integración Total* | Implementar sincronización diferida con `WorkManager`, descargar el modelo aprobado en `F1.1` e integrar en [PanelScreen.kt](../../android/app/src/main/java/co/edu/fup/innovatech/luma/ui/panel/PanelScreen.kt) el Panel de Equidad `F3.1` con los datos y métricas entregados por Yefry. | Probar consistencia de estados de revisión tras sincronización diferida junto con Ana; apoyar pruebas integradas cruzadas entre los 3 roles (`Promotor`, `Especialista`, `Admin`). | Entregar modelos A/B y resultados de `gate/` consumibles por el Panel; conservar propiedad del pipeline, evaluación y exportación `.ms`. | Modo avión → capturar 3 casos → reconectar → llegan sin duplicados a `F2.1` → Laura revisa → Promotor ve *"Validado por dermatólogo"* en `F1.7` y `F3.1` muestra métricas reales. |
| **Sprint 5A (adicional, paralelo a Sprint 5)**<br>*Administración y Puestos de Salud* | **Ana María Tulande:** desarrollar el módulo autenticado del rol `ADMIN`; reemplazar la opción **Más** por **Puestos de Salud**. Mostrar listado por municipio y sede, y detalle con casos recibidos, pendientes de revisión y revisados/validados, con periodo de consulta. | **Laura:** conservar la propiedad del módulo Especialista y coordinar la definición de estados de revisión para que los conteos administrativos coincidan con el flujo real de F2. | **Yefry:** entregar las versiones aprobadas de los modelos A/B y sus métricas de Compuerta; no desarrolla las pantallas administrativas. | Acceso solo para `ADMIN`; métricas agregadas provenientes de la API, sin datos personales ni cifras ficticias. No equiparar cantidad de casos con personas impactadas: mostrar personas únicas solo cuando exista una definición y un método anonimizado aprobados; en caso contrario, indicar **No disponible**. |
| **Sprint 6**<br>*Despliegue Huawei Cloud y Demo Oficial* | Desplegar contenedores Docker (FastAPI + Keycloak) en **Huawei Cloud ECS** conectados a **RDS PostgreSQL** y **OBS**; empaquetar APK final y grabar los flujos Promotor y Administrador (F1/F3). | Ejecutar validación funcional y de permisos sobre el entorno real en Huawei Cloud y grabar demostración del flujo Especialista (`F2.1–F2.4`). | Ejecutar corrida final en **ModelArts**, entregar modelos A/B aprobados y sus artefactos/evaluaciones para el lanzamiento. | App operando extremo a extremo sobre Huawei Cloud, capturas Android reales y video de 1–2 min listos para la competencia. |

> **Nota:** Sprint 5A es una línea complementaria: no renumera ni modifica los Sprints 0–6 existentes. Puede avanzar en paralelo con Sprint 5 cuando estén disponibles los estados y agregados reales de casos/revisiones.

> **Decisión (Sprint 5):** la descarga del modelo aprobado en `F1.1` queda pendiente hasta tener acceso a Huawei Cloud (OBS y API desplegada), junto con el Sprint 6. Mientras tanto, el modelo aprobado por la Compuerta se empaqueta en la app (`android/app/src/main/assets/`) y se actualiza reemplazando el `.ms` y su tarjeta.

---

## 4. Paso a Paso Exclusivo para Ti (Laura) en Cada Sprint

1. **Sprint 0 (Ya completado en tu rama `dev_laura`):**
   - Contratos en [sprint0_contratos.md](../../docs/requisitos/sprint0_contratos.md) y diagrama ER en [base_datos.md](../../docs/arquitectura/base_datos.md).
   - Modelos Kotlin ([CaseStatus.kt](../../android/app/src/main/java/co/edu/fup/innovatech/luma/domain/model/CaseStatus.kt), [ClinicalReview.kt](../../android/app/src/main/java/co/edu/fup/innovatech/luma/domain/model/ClinicalReview.kt)), contrato [ClinicalReviewRepository.kt](../../android/app/src/main/java/co/edu/fup/innovatech/luma/data/remote/review/ClinicalReviewRepository.kt), esquemas [review.py](../../api/app/schemas/review.py) y tests unitarios.
   - *Siguiente acción:* Cuando Ana integre su base en `develop`, hacer `git fetch origin && git merge origin/develop` y abrir tu PR de Sprint 0.
2. **Sprint 1 (Pantallas `F2.1` y `F2.2` en Android):**
   - Crear paquete `co.edu.fup.innovatech.luma.ui.review` con:
     - `ReviewQueueViewModel.kt` y `ReviewQueueScreen.kt` (`F2.1`: filtros por sede del Cauca, clase predicha y grupo Fitzpatrick, selector de orden y vista explícita de cola vacía / servicio no conectado).
     - `CaseReviewDetailViewModel.kt` y `CaseReviewDetailScreen.kt` (`F2.2`: visor de lesión con controles de zoom `1,0x`, metadatos anónimos, puntajes del modelo, selector Fitzpatrick con muestras de color, switch *Candidato para entrenamiento* y botón *Guardar revisión* activo solo al elegir grupo Fitzpatrick).
   - Conectar `RoleFeature.REVIEW_CASES` hacia tu flujo de revisión una vez Ana haya subido el Micro-PR de dependencias de Sprint 1.
3. **Sprint 2 (Tabla `clinical_reviews` + Endpoints de Revisión + Conexión Retrofit):**
   - Actualizar `dev_laura` con el Docker PostgreSQL y base `api/app/db/` que habrá subido Ana.
   - Crear `api/app/db/models/review.py` (`ClinicalReviewRecord`), `api/app/services/review_service.py` y `api/app/routers/reviews.py` (4 endpoints).
   - Implementar `RemoteClinicalReviewRepository.kt` con `Retrofit` para que `F2.1` y `F2.2` lean y guarden revisiones reales contra el PostgreSQL en Docker.
4. **Sprint 3 (Seguridad OIDC del Especialista):**
   - Levantar el Docker de Keycloak configurado por Ana, iniciar sesión con la usuaria de prueba `Especialista` y verificar que FastAPI inyecte `reviewer_user_id` desde el token JWT.
   - Escribir `api/tests/test_reviews_authorization.py` comprobando que un `HEALTH_WORKER` recibe `403 Forbidden` en todos los endpoints `/api/v1/reviews/*` y que un caso ya revisado devuelve `409 Conflict`.
5. **Sprint 4 (Pantallas `F2.3` Confirmación y `F2.4` Historial de Revisados):**
   - Construir `ReviewConfirmationScreen.kt` (`F2.3`: resumen de etiqueta final, si confirmó o corrigió la app, casos pendientes en cola y botón *Siguiente caso*).
   - Construir `ReviewedHistoryScreen.kt` (`F2.4`: lista auditada mostrando conteo total/corregidos y tarjetas `App → Especialista · Fitzpatrick`) más barra inferior del Especialista (`Cola`, `Revisados`, `Perfil`).
6. **Sprint 5 y 6 (Pruebas Integradas con Promotor y Demo en Huawei Cloud):**
   - Ejecutar pruebas cruzadas junto con Ana (casos sincronizados con `WorkManager` → revisados en `F2` → reflejados como validados en `F1.7`) y validar sobre el despliegue en Huawei Cloud ECS + RDS + OBS.
