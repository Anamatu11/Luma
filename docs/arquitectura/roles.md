# Acceso y espacios por rol

## Roles de la aplicación

| Rol | Acceso en Android |
|---|---|
| Promotor (`HEALTH_WORKER`) | Registro de casos y consulta de sus casos |
| Especialista (`CLINICAL_REVIEWER`) | Bandeja de revisión |
| Administrador (`ADMIN`) | Panel de equidad, usuarios y configuración |

La matriz de acceso vive en `UserRole`/`RoleFeature` dentro del dominio Android. La navegación solo registra pantallas autorizadas para el rol de la sesión, y se reinicia al cambiar usuario o rol. Estas comprobaciones son de experiencia de usuario: **no sustituyen la autorización del servidor**.

## Límite de autenticación actual

La API solo implementa `/health`; no existen proveedor de identidad, usuarios, almacenamiento ni endpoints de casos, revisiones o administración. Por tanto:

- Android falla de forma cerrada si no recibe una `UserSession`.
- La sesión debe ser construida por una integración de identidad verificada; la app no permite escoger rol ni confiar en un rol recibido de la interfaz.
- No guardar contraseñas ni tokens dentro de `UserSession`.
- Antes de producción, acordar un proveedor (por ejemplo, OIDC) y validar en la API la firma, emisor, audiencia, expiración y claims de rol en cada operación protegida.
- El servidor debe denegar por defecto y aplicar permisos también al ámbito de los datos (por ejemplo, limitar al promotor a sus casos). Ocultar una pantalla en Android nunca es un control de seguridad.

## Funcionalidad pendiente de servicios

Las pantallas de captura y resultado siguen siendo prototipos. Las listas de casos, la revisión clínica, la gestión de usuarios y la configuración muestran estados explícitos de servicio no conectado; no usan datos falsos ni simulan autenticación. El panel de equidad también requiere métricas reales de la API.

## Próximos pasos de integración

1. Elegir proveedor de identidad y definir cómo se aprovisiona y revoca cada rol.
2. Implementar adaptador de autenticación Android que entregue una sesión solo tras validar identidad.
3. Implementar verificación de tokens y autorización por rol/propietario en FastAPI.
4. Definir persistencia y contratos para casos, revisiones, usuarios y métricas.
5. Conectar los espacios a esos contratos, con estados de carga, error y vacío, y pruebas de acceso para cada rol.
