# Contratos Compartidos y Módulo Especialista — Sprint 0

Acuerdos de modelo de datos, ciclo de estados, privacidad (Ley 1581 de 2012) y autorización en servidor entre **Promotor (`HEALTH_WORKER`)** y **Especialista (`CLINICAL_REVIEWER`)**, alineados con las tablas reales de `develop`.

---

## 1. Ciclo de Estados del Caso (`CaseStatus`)

| Estado | Dónde existe | Etiqueta en UI | Quién lo ve | Transición |
| :--- | :--- | :--- | :--- | :--- |
| `PENDING_SYNC` | Solo Android (`case_queue`, `syncedAt == null`) | Pendiente de envío | Solo Promotor propietario (`F1.1`, `F1.7`) | Pasa a `SUBMITTED` al confirmarse `POST /api/v1/cases` |
| `SUBMITTED` | PostgreSQL (`cases.status`) | En revisión | Promotor propietario (`F1.7`) y Especialistas en Cola (`F2.1`, `F2.2`) | Pasa a `REVIEWED` cuando el Especialista guarda en `POST /api/v1/reviews/cases/{case_id}` |
| `REVIEWED` | PostgreSQL (`cases.status` + fila en `clinical_reviews`) | Validado por dermatólogo | Especialistas en Historial (`F2.4`) y Promotor propietario (`F1.7`) | Estado final auditable; si `consent_research = false`, se elimina la foto (`image_deleted_at`) |

---

## 2. Proyección Anónima de `cases` para el Especialista (`F2.1` y `F2.2`)

- **Aislamiento estricto de datos personales:** La tabla `consent_evidence` (firma o nombre del testigo) es exclusiva de auditoría administrativa; **ningún endpoint del Especialista lee ni expone `consent_evidence`**.
- **Campos leídos de `cases`:** `id`, `health_facility`, `health_facility_code`, `body_zone` (`BodyZone`), `evolution` (`Evolution`), `evolution_amount`, `evolution_unit` (`TimeUnit`), `approx_age`, `approx_age_unit` (`TimeUnit`), `sex` (`Sex`), `consent_research` (`bool`), `predicted_class` (`LesionClass?`, `null` si fue no concluyente), `score_malignant`, `score_benign`, `score_non_neoplastic`, `model_version`, `image_object_key` (servido mediante acceso temporal si `image_deleted_at` es `null`), `status`, `captured_at` y `received_at`.

---

## 3. Modelo de Revisión Clínica (`clinical_reviews` — `F2.2` a `F2.4`)

La revisión **nunca sobrescribe** `predicted_class` ni los puntajes originales en `cases`.

| Campo | Tipo | Obligatorio | Regla de negocio |
| :--- | :--- | :---: | :--- |
| `id` | `UUID` | Sí | Llave primaria de la revisión |
| `case_id` | `UUID` (`UNIQUE`, `FK -> cases.id`) | Sí | Una revisión por caso; si ya está `REVIEWED`, responde `409 Conflict` |
| `reviewer_user_id` | `UUID` (`FK -> users.id`) | Sí | Tomado por FastAPI desde `get_current_user` (JWT OIDC); prohibido enviarlo desde Android |
| `final_label` | `LesionClass` | Sí | `MALIGNANT`, `BENIGN` o `NON_NEOPLASTIC` |
| `fitzpatrick_group` | `FitzpatrickGroup` | **Sí** | `I_II`, `III_IV` o `V_VI`. Obligatorio en UI (`F2.2`) y en API |
| `outcome` | `ReviewOutcome` | Sí | `CONFIRMED` si `predicted_class != null` y coincide con `final_label`; `CORRECTED` en caso contrario |
| `suggested_action` | `SuggestedAction` | **Sí** (API) | `PRIORITY_MEDICAL_EVALUATION` (Valoración médica prioritaria), `NON_URGENT_MEDICAL_EVALUATION` (Valoración médica no urgente) o `NO_CONSULTATION_NEEDED` (Sin hallazgos que requieran consulta). Visible para el Promotor dueño en `GET /api/v1/cases/mine` junto con `reviewed_at`. No es diagnóstico ni remisión: el Promotor orienta a consulta con médico general. Nulo solo en revisiones anteriores a la migración `0005` |
| `comment` | `String?` (máx. 1000) | No | Observaciones clínicas sin datos personales |
| `candidate_for_training` | `Boolean` | Sí | Por defecto `false`. **Si `cases.consent_research == false`, debe ser obligatoriamente `false`** (`422` si se intenta activar). Nunca dispara reentrenamiento automático |
| `reviewed_at` | `datetime` (UTC) | Sí | Generado por el servidor al guardar |

---

## 4. Permisos del Rol `CLINICAL_REVIEWER` en FastAPI

Protegidos mediante `Depends(require_role(UserRole.CLINICAL_REVIEWER))` de `app.core.auth`:

| Endpoint | `HEALTH_WORKER` | `CLINICAL_REVIEWER` | `ADMIN` | Regla de autorización y datos |
| :--- | :---: | :---: | :---: | :--- |
| `POST /api/v1/cases` y `GET /api/v1/cases/mine` | Permitido | `403` | `403` | Exclusivo del Promotor sobre sus propios casos |
| `GET /api/v1/reviews/queue` | `403` | Permitido | `403` | Solo casos con `consent_analysis = true` y `status = SUBMITTED` |
| `GET /api/v1/reviews/cases/{case_id}` | `403` | Permitido | `403` | Proyección anónima de `cases` (sin `consent_evidence`) |
| `POST /api/v1/reviews/cases/{case_id}` | `403` | Permitido | `403` | Valida `fitzpatrick_group` y `consent_research`; pasa caso a `REVIEWED` |
| `GET /api/v1/reviews/history` | `403` | Permitido | `403` | Lista casos revisados con comparación `App -> Especialista` |
