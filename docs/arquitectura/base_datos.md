# Arquitectura de Base de Datos y Diagrama Entidad-Relación (LUMA)

LUMA separa la base local cifrada del teléfono (**Android Room + SQLCipher**) y la base relacional del servidor (**PostgreSQL en Docker / Huawei Cloud RDS**). Las fotos y firmas cifradas se guardan en **`storage/` (dev) o Huawei Cloud OBS (prod)**, nunca dentro de PostgreSQL.

---

## 1. Diagrama ER — Servidor Central (PostgreSQL / RDS)

```mermaid
erDiagram
    USERS ||--o{ CASES : "crea (created_by_user_id)"
    CASES ||--|| CONSENT_EVIDENCE : "respalda_autorizacion (solo ADMIN)"
    USERS ||--o{ CLINICAL_REVIEWS : "revisa (reviewer_user_id)"
    CASES ||--o| CLINICAL_REVIEWS : "valida (1 a 0..1)"

    USERS {
        uuid id PK "ID interno de LUMA"
        varchar oidc_issuer UK "uq_users_oidc_identity"
        varchar oidc_subject UK "uq_users_oidc_identity"
        varchar display_name
        varchar role "HEALTH_WORKER | CLINICAL_REVIEWER | ADMIN"
        varchar health_facility "NULLABLE"
        boolean is_active
        timestamptz created_at
    }

    CASES {
        uuid id PK "UUID creado en Android (idempotencia)"
        uuid created_by_user_id FK "-> USERS.id"
        varchar health_facility
        varchar health_facility_code "NULLABLE (codigo REPS)"
        varchar body_zone "HEAD_NECK | TRUNK | RIGHT_ARM | LEFT_ARM | RIGHT_LEG | LEFT_LEG"
        varchar evolution "UNDER_1_MONTH | FROM_1_TO_6_MONTHS | OVER_6_MONTHS | UNKNOWN"
        integer approx_age
        varchar approx_age_unit "DAYS | WEEKS | MONTHS | YEARS"
        smallint evolution_amount "NULLABLE"
        varchar evolution_unit "NULLABLE"
        varchar sex "FEMALE | MALE | UNDISCLOSED"
        boolean consent_analysis "CHECK = true"
        boolean consent_research "Habilita elegibilidad de entrenamiento"
        varchar consent_method "SIGNATURE | VERBAL_WITH_WITNESS"
        varchar consent_signer "SELF | LEGAL_REPRESENTATIVE (menor de 18); null antes de v5"
        varchar predicted_class "NULLABLE: MALIGNANT | BENIGN | NON_NEOPLASTIC"
        float score_malignant "0..1"
        float score_benign "0..1"
        float score_non_neoplastic "0..1"
        varchar model_version
        varchar image_object_key "NULLABLE (ruta en storage/ u OBS)"
        varchar image_media_type "NULLABLE"
        timestamptz image_deleted_at "Borrado tras revision si consent_research = false"
        varchar status "SUBMITTED | REVIEWED"
        timestamptz captured_at
        timestamptz received_at
    }

    CONSENT_EVIDENCE {
        uuid case_id PK,FK "-> CASES.id (nunca expuesta a Especialista)"
        varchar consent_text_version
        varchar signature_object_key "NULLABLE"
        varchar witness_name "NULLABLE"
        timestamptz recorded_at
        timestamptz received_at
    }

    CLINICAL_REVIEWS {
        uuid id PK
        uuid case_id FK "UNIQUE -> CASES.id"
        uuid reviewer_user_id FK "-> USERS.id (desde JWT)"
        varchar final_label "MALIGNANT | BENIGN | NON_NEOPLASTIC"
        varchar fitzpatrick_group "NOT NULL: I_II | III_IV | V_VI"
        varchar outcome "CONFIRMED | CORRECTED"
        varchar suggested_action "PRIORITY_MEDICAL_EVALUATION | NON_URGENT_MEDICAL_EVALUATION | NO_CONSULTATION_NEEDED (null antes de 0005)"
        varchar comment "NULLABLE (max 1000)"
        boolean candidate_for_training "DEFAULT false (requiere consent_research)"
        timestamptz reviewed_at
    }
```

---

## 2. Diagrama ER — Móvil Offline-First (Android Room + SQLCipher)

Tablas locales del Promotor (`CaseEntities.kt`), cifradas con `SQLCipher` y fotos en `noBackupFilesDir/cases/`:

```mermaid
erDiagram
    CASE_INTAKE_DRAFTS {
        string id PK "UUID borrador local"
        string healthFacility
        string healthFacilityCode
        string patientFullName "Solo borrador local cifrado; no sale a la cola"
        string bodyZone
        string evolution
        int approxAge
        string sex
        boolean consentAnalysis
        boolean consentResearch
        string consentMethod
        string consentSigner
        bigint consentRecordedAt
    }

    CASE_QUEUE {
        string id PK "UUID anonimo listo para sincronizar"
        string imagePath "Archivo cifrado AES-GCM local"
        string healthFacility
        string bodyZone
        string evolution
        int approxAge
        string sex
        boolean consentAnalysis
        boolean consentResearch
        string classificationType "CONCLUSIVE | INCONCLUSIVE"
        string predictedClass "NULLABLE"
        float scoreMalignant
        float scoreBenign
        float scoreNonNeoplastic
        string modelVersion
        bigint createdAt
        bigint syncedAt "NULLABLE mientras esta PENDING_SYNC"
    }
```
