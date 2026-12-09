# Autenticación OIDC del Rol Especialista (`CLINICAL_REVIEWER`) — Sprint 3

## 1. Principios de Seguridad Verificados

1. **Identidad desacoplada:** FastAPI valida firma `RS256` contra el `JWKS` de Keycloak (`iss`, `aud = luma-android`, `exp`) y traduce `(oidc_issuer, oidc_subject)` al `users.id` (`UUID`) interno de LUMA.
2. **Autoridad exclusiva de LUMA sobre el rol:** Los *claims* de rol externos del token no otorgan permisos; FastAPI verifica `users.role == CLINICAL_REVIEWER` y `users.is_active == true` en PostgreSQL.
3. **Trazabilidad inmutable:** `clinical_reviews.reviewer_user_id` se toma únicamente del usuario autenticado en el servidor; cualquier intento de enviarlo en el cuerpo JSON es rechazado (`422`).
4. **Aislamiento de perfiles de desarrollo:** En compilaciones `debug`, los perfiles locales sin sesión OIDC nunca ejecutan solicitudes HTTP autenticadas hacia `/api/v1/reviews/*`.

---

## 2. Aprovisionamiento de una Cuenta Especialista con Keycloak (Docker / ECS)

1. Con PostgreSQL, migraciones (`alembic upgrade head`) y Keycloak activos, crear un usuario de desarrollo en la consola de Keycloak (`http://localhost:8080`, realm `luma`) y copiar su **User ID (`sub`)**.
2. Registrar y habilitar el rol `CLINICAL_REVIEWER` en la base de datos de LUMA desde `api/`:
   ```bash
   python -m app.scripts.provision_user \
     --subject "<KEYCLOAK_USER_ID>" \
     --display-name "Dra. Sofía Caicedo" \
     --role CLINICAL_REVIEWER
   ```
3. Para probar desde el emulador Android o dispositivo físico por USB conservando el mismo `issuer` (`http://localhost:8080/realms/luma`):
   ```bash
   adb reverse tcp:8080 tcp:8080
   adb reverse tcp:8000 tcp:8000
   ```