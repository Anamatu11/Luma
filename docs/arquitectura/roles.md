# Acceso y espacios por rol

## Roles de la aplicación

| Rol | Acceso en Android |
|---|---|
| Promotor (`HEALTH_WORKER`) | Registro de casos y consulta de sus casos |
| Especialista (`CLINICAL_REVIEWER`) | Bandeja de revisión |
| Administrador (`ADMIN`) | Panel de equidad, versiones del modelo, usuarios, Puestos de Salud y configuración |

La matriz de acceso vive en `UserRole`/`RoleFeature` dentro del dominio Android. La navegación solo registra pantallas autorizadas para el rol de la sesión, y se reinicia al cambiar usuario o rol. Estas comprobaciones son de experiencia de usuario: **no sustituyen la autorización del servidor**.

## Límite de autenticación actual

FastAPI valida JWT OIDC RS256 (firma mediante JWKS, emisor, audiencia y expiración) en las rutas
protegidas. La identidad `(issuer, subject)` debe estar habilitada previamente en `users`; el
servidor obtiene el rol exclusivamente de esa fila. `GET /api/v1/auth/me` entrega al cliente la
identidad y rol verificados. Keycloak local y AppAuth con PKCE habilitaron el flujo mínimo de Sprint 2 (desde diciembre de 2026 la app inicia sesión con usuario y contraseña en su propia pantalla; ver `seguridad_inicio_sesion.md`);
la persistencia cifrada de sesión y el modo offline se amplían en Sprint 3. Si falta configuración,
las rutas protegidas fallan de forma cerrada.

- Android falla de forma cerrada si no recibe una `UserSession`.
- La sesión debe ser construida por una integración de identidad verificada; la app no permite escoger rol ni confiar en un rol recibido de la interfaz (la única excepción es el selector de desarrollo de `src/debug`, ausente en release).
- No guardar contraseñas ni tokens dentro de `UserSession`.
- No existe auto-registro de usuarios: la relación OIDC y el rol se aprovisionan en la base de LUMA.
- Los roles y permisos del dominio pertenecen a LUMA, no al cliente Android ni exclusivamente a Keycloak. Así pueden cambiar el proveedor de identidad sin migrar la autorización del dominio.
- El servidor debe denegar por defecto y aplicar permisos también al ámbito de los datos (por ejemplo, limitar al promotor a sus casos). Ocultar una pantalla en Android nunca es un control de seguridad.
- Las cuentas de Ana y Laura para la integración inicial serán cuentas de prueba de desarrollo. No incluir credenciales, tokens ni datos reales de pacientes en Git.

## Funcionalidad pendiente de servicios

La API implementa `GET /api/v1/auth/me`, `POST /api/v1/cases`, `GET /api/v1/cases/mine` y acceso
autorizado a la imagen. Los archivos de imagen y firma se cifran en almacenamiento local con
AES-256-GCM. F1.7 consulta los casos del usuario autenticado; no usa el selector debug como identidad.
El envío móvil completo sigue pendiente de cámara e inferencia. La revisión clínica, la gestión de
usuarios, las versiones del modelo, las métricas por Puesto de Salud y la configuración siguen
pendientes de sus servicios, sin datos falsos ni autenticación simulada. El panel de equidad también
requiere métricas reales de la API.

## Inicio del Promotor (F1.1)

La pantalla inicial del Promotor presenta conexión, cola de envío, casos del día, revisiones clínicas y aviso de actualización mediante `PromoterHomeUiState`. Mientras esas fuentes no existan (Room, conectividad, API), todos los valores son `null` y se muestran como no disponibles (`—`); nunca se presentan números inventados.

F1.7 muestra estados de carga, error, vacío y la lista del API autenticado. Ayuda conserva su estado
informativo y el perfil muestra la identidad validada.

## Sesión de desarrollo (solo debug)

Para probar la navegación en debug existe `DevSessionGate` en dos versiones con el mismo nombre:

| Source set | Comportamiento |
|---|---|
| `src/debug/.../dev/` | Permite iniciar sesión OIDC o usar un perfil de prueba (Promotor, Especialista, Administrador) con franja visible "Perfil de prueba". |
| `src/release/.../dev/` | No crea perfiles de prueba; sin sesión OIDC la app queda en "Inicia sesión para continuar". |

Como el código de perfiles de prueba vive en `src/debug`, estos nunca llegan al APK de producción.
Un perfil de prueba **no es autenticación** ni autoriza llamadas al API; solo AppAuth con el JWT
validado por FastAPI permite consultar los servicios protegidos.
