# Inicio de sesión nativo con usuario y contraseña: decisión de seguridad

**Estado:** adoptada (diciembre de 2026). Reemplaza el flujo por navegador (AppAuth con PKCE).

## 1. Decisión

La app Android pide usuario y contraseña en su propia pantalla y los cambia por tokens en Keycloak
con la concesión *Resource Owner Password Credentials* (RFC 6749 §4.3, "Direct Access Grants" en
Keycloak). El usuario ya no sale de la app hacia la página de Keycloak.

Keycloak sigue siendo la única autoridad de identidad: valida la contraseña, aplica el bloqueo por
fuerza bruta y la política de contraseñas, y emite los tokens. El API de LUMA no cambia: valida el
JWT y toma el rol de su propia base de datos.

## 2. Contexto y por qué nos apartamos de la recomendación general

La guía de buenas prácticas de OAuth (RFC 9700, §2.4) dice que esta concesión **no debe usarse**,
porque la app conoce la contraseña y porque impide que el proveedor de identidad añada pasos como
el segundo factor. No lo ocultamos: es una desviación consciente, por estas razones:

- **App propia (*first-party*) y sin terceros.** El mismo equipo desarrolla la app, el Keycloak y
  el API. No hay aplicaciones de terceros que deban iniciar sesión con cuentas de LUMA, que es el
  caso para el que se diseñó el flujo por navegador. RFC 6749 admite esta concesión cuando existe
  una relación de alta confianza entre el usuario y el cliente.
- **Usuarios y contexto de campo.** Promotores de salud en zonas rurales del Cauca, con celulares de
  gama baja y conexión intermitente. Salir a un navegador y volver confundía y fallaba cuando la
  conexión se caía a mitad del proceso.
- **Cuentas administradas.** Las cuentas las crea el administrador de LUMA. No hay registro
  público ni recuperación de contraseña por correo.

## 3. Controles que compensan el riesgo

| # | Control | Dónde |
|---|---|---|
| 1 | La contraseña solo viaja en una petición POST al endpoint de tokens de Keycloak. Nunca llega al API de LUMA. | `PasswordLogin.signIn` |
| 2 | En release solo se permite HTTPS. HTTP se acepta únicamente hacia `localhost:8080` en compilaciones de desarrollo. | `LumaAuthConfig.connectionBuilder` |
| 3 | La contraseña nunca se guarda ni se escribe en logs. Se usa un campo seguro de Compose (no permite copiar ni cortar), no entra en el estado guardado de la Activity y se borra al enviar. | `WelcomeScreen` |
| 4 | Los tokens se guardan cifrados con AES-GCM y una llave del Android Keystore. `allowBackup=false`. | `EncryptedAuthSessionStore`, manifiesto |
| 5 | Bloqueo por fuerza bruta en Keycloak: tras 5 fallos, espera creciente hasta 15 minutos. El bloqueo es temporal, para que un atacante no pueda dejar cuentas bloqueadas para siempre. | `luma-realm.json` |
| 6 | Pausa local de 30 segundos en la app tras 5 fallos seguidos. | `MainActivity.registerLoginFailure` |
| 7 | Mismo mensaje para contraseña incorrecta, usuario inexistente, cuenta bloqueada o deshabilitada, para no revelar qué cuentas existen. | `classifyLoginError` |
| 8 | Mínimo privilegio en el cliente `luma-android`: público (sin secreto dentro del APK), con los flujos estándar e implícito apagados. Solo queda activo el inicio directo. | `luma-realm.json` |
| 9 | Política de contraseñas: mínimo 8 caracteres, distinta del usuario y del correo. | `luma-realm.json` |
| 10 | AppAuth valida el ID token (emisor, audiencia y vigencia). El API valida el access token con RS256 contra el JWKS (`iss`, `aud`, `exp`). | AppAuth, `api/app/core/auth.py` |
| 11 | El rol nunca sale del token. LUMA lo toma de `users.role` y exige `is_active`. | API |
| 12 | Cierre de sesión tras 5 minutos sin uso, también para la sincronización en segundo plano. | `SessionInactivityPolicy` |
| 13 | Solo el administrador restablece contraseñas: no hay recuperación por correo que se pueda abusar. | Pantalla de inicio ("¿Olvidaste tu contraseña?") |

## 4. Riesgos que quedan y cómo se tratan

| Riesgo | Tratamiento |
|---|---|
| La app maneja la contraseña en memoria durante la petición. | Es nuestra propia app firmada. Una app falsa podría imitar cualquier formulario de inicio, también el de un navegador. La contraseña se borra del campo al enviarla. |
| No hay segundo factor (MFA). | Keycloak admite un código OTP en esta misma concesión (parámetro `totp`). Queda como trabajo futuro, si el contexto de campo lo permite. |
| El realm de desarrollo tiene `sslRequired: none`. | Solo para el Keycloak local. En producción (Huawei Cloud ECS) se usa `sslRequired: external` o `all`, detrás de HTTPS. |
| Un atacante puede bloquear temporalmente una cuenta probando contraseñas. | El bloqueo es temporal (máximo 15 minutos). El administrador puede desbloquear la cuenta desde Keycloak. |

## 5. Cómo aplicar los ajustes de Keycloak

`infra/keycloak/luma-realm.json` solo se importa cuando el volumen de Keycloak está vacío. Para un
Keycloak que ya tiene usuarios, ejecuta desde la raíz del repositorio (PowerShell 7, con el
contenedor encendido):

```powershell
.\infra\keycloak\habilitar-login-directo.ps1
```

El script activa el inicio directo, apaga los flujos que ya no se usan y configura el bloqueo y la
política de contraseñas. Toma las credenciales de administrador de las variables del contenedor, así
que no las escribe en el script ni las muestra en pantalla. La política de contraseñas se aplica al
crear o cambiar una contraseña: las cuentas de prueba que ya existen siguen funcionando.
