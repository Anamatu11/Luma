#Requires -Version 7.3
# Aplica a un Keycloak que ya está corriendo los ajustes de inicio de sesión de luma-realm.json.
# El archivo del realm solo se importa la primera vez (volumen vacío); este script actualiza un
# realm existente sin borrar usuarios.
#
# Uso (PowerShell, con el contenedor de Keycloak encendido):
#   .\infra\keycloak\habilitar-login-directo.ps1
#   .\infra\keycloak\habilitar-login-directo.ps1 -Container otro-nombre
#
# Usa las credenciales de administrador que el contenedor ya tiene en sus variables de entorno, así
# que no se escriben aquí ni se muestran en pantalla.
param(
    [string]$Container = "luma-keycloak-dev",
    [string]$Realm = "luma",
    [string]$ClientId = "luma-android"
)

$ErrorActionPreference = "Stop"
$kcadm = "/opt/keycloak/bin/kcadm.sh"

function Invoke-Kcadm([string]$Arguments) {
    # sh -c dentro del contenedor: las variables $KC_BOOTSTRAP_* se leen allá, no en este equipo.
    $script = "$kcadm config credentials --config /tmp/kcadm.config --server http://localhost:8080 --realm master --user `"`$KC_BOOTSTRAP_ADMIN_USERNAME`" --password `"`$KC_BOOTSTRAP_ADMIN_PASSWORD`" >/dev/null && $kcadm $Arguments --config /tmp/kcadm.config"
    $output = docker exec $Container sh -c $script
    if ($LASTEXITCODE -ne 0) { throw "kcadm falló: $Arguments" }
    return $output
}

Write-Host "1/3 Buscando el cliente $ClientId en el realm $Realm..."
$id = (Invoke-Kcadm "get clients -r $Realm -q clientId=$ClientId --fields id --format csv --noquotes").Trim()
if (-not $id) { throw "No se encontró el cliente $ClientId" }

Write-Host "2/3 Cliente: inicio directo activo; flujo por navegador e implícito apagados..."
Invoke-Kcadm "update clients/$id -r $Realm -s directAccessGrantsEnabled=true -s standardFlowEnabled=false -s implicitFlowEnabled=false" | Out-Null

Write-Host "3/3 Realm: bloqueo por fuerza bruta y política de contraseñas..."
Invoke-Kcadm ("update realms/$Realm " +
    "-s bruteForceProtected=true -s permanentLockout=false -s failureFactor=5 " +
    "-s waitIncrementSeconds=60 -s maxFailureWaitSeconds=900 -s maxDeltaTimeSeconds=43200 " +
    "-s quickLoginCheckMilliSeconds=1000 -s minimumQuickLoginWaitSeconds=60 " +
    "-s 'passwordPolicy=length(8) and notUsername and notEmail'") | Out-Null

Write-Host "Listo. Verificación:"
Invoke-Kcadm "get clients/$id -r $Realm --fields clientId,directAccessGrantsEnabled,standardFlowEnabled,implicitFlowEnabled"
Invoke-Kcadm "get realms/$Realm --fields bruteForceProtected,failureFactor,maxFailureWaitSeconds,passwordPolicy"
