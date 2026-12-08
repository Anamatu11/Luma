# Acceso y espacios por rol

## Roles de la aplicación

| Rol | Acceso en Android |
|---|---|
| Promotor (`HEALTH_WORKER`) | Registro de casos y consulta de sus casos |
| Especialista (`CLINICAL_REVIEWER`) | Bandeja de revisión |
| Administrador (`ADMIN`) | Panel de equidad, usuarios y configuración |

La matriz de acceso vive en `UserRole`/`RoleFeature` dentro del dominio Android. La navegación solo registra pantallas autorizadas para el rol de la sesión, y se reinicia al cambiar usuario o rol. Estas comprobaciones son de experiencia de usuario: **no sustituyen la autorización del servidor**.

## Límite de autenticación actual

La API solo implementa `/health`; no existen proveedor de identidad, usuarios, almacenamiento ni endpoints de casos, revisiones o administración. Keycloak queda elegido como proveedor para desarrollo y pruebas OIDC, sujeto a los requisitos de despliegue de la competencia. Por tanto:

- Android falla de forma cerrada si no recibe una `UserSession`.
- La sesión debe ser construida por una integración de identidad verificada; la app no permite escoger rol ni confiar en un rol recibido de la interfaz (la única excepción es el selector de desarrollo de `src/debug`, ausente en release).
- No guardar contraseñas ni tokens dentro de `UserSession`.
- FastAPI debe validar firma, emisor, audiencia y expiración del token OIDC; luego relacionar `(issuer, subject)` con un usuario interno de LUMA y consultar sus roles en la base de LUMA.
- Los roles y permisos del dominio pertenecen a LUMA, no al cliente Android ni exclusivamente a Keycloak. Así pueden cambiar el proveedor de identidad sin migrar la autorización del dominio.
- El servidor debe denegar por defecto y aplicar permisos también al ámbito de los datos (por ejemplo, limitar al promotor a sus casos). Ocultar una pantalla en Android nunca es un control de seguridad.
- Las cuentas de Ana y Laura para la integración inicial serán cuentas de prueba de desarrollo. No incluir credenciales, tokens ni datos reales de pacientes en Git.

## Funcionalidad pendiente de servicios

Las pantallas de captura y resultado siguen siendo prototipos. Las listas de casos, la revisión clínica, la gestión de usuarios y la configuración muestran estados explícitos de servicio no conectado; no usan datos falsos ni simulan autenticación. El panel de equidad también requiere métricas reales de la API.

## Inicio del Promotor (F1.1)

La pantalla inicial del Promotor presenta conexión, cola de envío, casos del día, revisiones clínicas y aviso de actualización mediante `PromoterHomeUiState`. Mientras esas fuentes no existan (Room, conectividad, API), todos los valores son `null` y se muestran como no disponibles (`—`); nunca se presentan números inventados.

Las pestañas de casos, ayuda y perfil son actualmente marcadores de navegación.

## Sesión de desarrollo (solo debug)

Para probar las pantallas de cada rol antes del inicio de sesión OIDC (Sprint 3) existe `DevSessionGate` en dos versiones con el mismo nombre:

| Source set | Comportamiento |
|---|---|
| `src/debug/.../dev/` | Muestra un selector de rol de prueba (Promotor, Especialista, Administrador) y una franja visible "Perfil de prueba" con opción *Cambiar perfil*. |
| `src/release/.../dev/` | No crea sesión: la app queda en "Inicia sesión para continuar". |

Como el código de `src/debug` no se compila en la variante `release`, el selector de rol nunca llega al APK de producción. Esta sesión **no es autenticación**: en el Sprint 3 la versión release recibirá la sesión validada por Keycloak.
