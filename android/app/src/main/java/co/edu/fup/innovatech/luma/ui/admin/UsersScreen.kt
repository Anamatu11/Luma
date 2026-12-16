package co.edu.fup.innovatech.luma.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.data.local.HealthFacility
import co.edu.fup.innovatech.luma.data.local.filterHealthFacilities
import co.edu.fup.innovatech.luma.data.local.loadCaucaHealthFacilities
import co.edu.fup.innovatech.luma.data.remote.admin.AdminUser
import co.edu.fup.innovatech.luma.data.remote.admin.AdminUserChanges
import co.edu.fup.innovatech.luma.data.remote.admin.AdminUsersRepository
import co.edu.fup.innovatech.luma.data.remote.admin.AdminUsersResult
import co.edu.fup.innovatech.luma.domain.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val StatusGood = Color(0xFF0AAC23)
private val CardOutline = Color(0xFFE1E4E8)
private const val MAX_FACILITY_LENGTH = 120

private sealed interface UsersState {
    data object Loading : UsersState
    data class Loaded(val users: List<AdminUser>) : UsersState
    data class Message(val text: String, val canRetry: Boolean) : UsersState
}

/** Gestión de usuarios del Administrador: ver cuentas, cambiar rol, sede y estado. */
@Composable
fun UsersScreen(
    repository: AdminUsersRepository?,
    currentUserId: String,
    modifier: Modifier = Modifier,
) {
    var reloads by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<UsersState>(UsersState.Loading) }
    var roleFilter by rememberSaveable { mutableStateOf<UserRole?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AdminUser?>(null) }

    LaunchedEffect(reloads, repository) {
        if (repository == null) {
            state = UsersState.Message("Configura la URL de la API para ver los usuarios.", false)
            return@LaunchedEffect
        }
        state = UsersState.Loading
        state = when (val result = repository.users()) {
            is AdminUsersResult.Success -> UsersState.Loaded(result.value)
            AdminUsersResult.SignInRequired -> UsersState.Message(
                "Inicia sesión con una cuenta de Administrador para ver los usuarios. " +
                    "Los perfiles de prueba no consultan la API.",
                canRetry = false,
            )
            AdminUsersResult.Forbidden -> UsersState.Message("Tu cuenta no tiene permiso de Administrador en LUMA.", false)
            is AdminUsersResult.Rejected -> UsersState.Message(result.message, true)
            is AdminUsersResult.Unavailable -> UsersState.Message(result.message, true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Usuarios", style = MaterialTheme.typography.headlineSmall)

        when (val current = state) {
            UsersState.Loading -> CircularProgressIndicator()
            is UsersState.Message -> {
                Text(current.text, style = MaterialTheme.typography.bodyLarge)
                if (current.canRetry) Button(onClick = { reloads++ }) { Text("Reintentar") }
            }
            is UsersState.Loaded -> {
                val matches = searchUsers(current.users, roleFilter, query)
                val visible = if (query.isBlank() && !showAll) matches.take(RECENT_USERS) else matches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RoleFilter(
                        roleFilter,
                        onSelect = {
                            roleFilter = it
                            showAll = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                    UserCounts(current.users, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar por nombre") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Borrar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    when {
                        query.isNotBlank() -> "${plural(matches.size, "resultado", "resultados")} para \"${query.trim()}\""
                        showAll || matches.size <= RECENT_USERS -> "Cuentas"
                        else -> "Cuentas más recientes"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                visible.forEach { user ->
                    UserCard(user, isCurrentUser = user.id == currentUserId, onClick = { editing = user })
                }
                if (matches.isEmpty()) {
                    Text(
                        if (query.isNotBlank()) "No hay cuentas con ese nombre." else "No hay cuentas con este rol.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                if (query.isBlank() && matches.size > RECENT_USERS) {
                    TextButton(onClick = { showAll = !showAll }) {
                        Text(
                            if (showAll) "Ver solo las $RECENT_USERS más recientes"
                            else "Ver las ${matches.size} cuentas",
                        )
                    }
                }
                CreateAccountNote()
                OutlinedButton(onClick = { reloads++ }) { Text("Actualizar") }
            }
        }
    }

    editing?.let { user ->
        if (repository != null) {
            EditUserDialog(
                user = user,
                isCurrentUser = user.id == currentUserId,
                repository = repository,
                onDismiss = { editing = null },
                onSaved = {
                    editing = null
                    reloads++
                },
            )
        }
    }
}

internal const val RECENT_USERS = 3

/** Cuentas del rol elegido, o todas. */
internal fun filterUsers(users: List<AdminUser>, role: UserRole?): List<AdminUser> =
    if (role == null) users else users.filter { it.role == role }

/**
 * Cuentas del rol elegido cuyo nombre contiene la búsqueda (sin tildes ni mayúsculas), de la más
 * reciente a la más antigua.
 */
internal fun searchUsers(users: List<AdminUser>, role: UserRole?, query: String): List<AdminUser> {
    val needle = normalizeName(query.trim())
    return filterUsers(users, role)
        .filter { needle.isEmpty() || normalizeName(it.displayName).contains(needle) }
        .sortedByDescending { it.createdAt }
}

private fun normalizeName(value: String): String =
    java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase(java.util.Locale.ROOT)

@Composable
private fun RoleFilter(selected: UserRole?, onSelect: (UserRole?) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedCard(
            onClick = { open = true },
            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = "Rol: ${selected?.displayName ?: "Todos"}. Toca para cambiar."
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Rol", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(selected?.displayName ?: "Todos", style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Color.White) {
            DropdownMenuItem(text = { Text("Todos") }, onClick = { open = false; onSelect(null) })
            UserRole.entries.forEach { role ->
                DropdownMenuItem(text = { Text(role.displayName) }, onClick = { open = false; onSelect(role) })
            }
        }
    }
}

@Composable
private fun UserCounts(users: List<AdminUser>, modifier: Modifier = Modifier) {
    val active = users.count { it.isActive }
    Column(modifier = modifier) {
        Text("${plural(users.size, "cuenta", "cuentas")}", style = MaterialTheme.typography.titleMedium)
        Text(
            "${plural(active, "activa", "activas")} · ${plural(users.size - active, "inactiva", "inactivas")}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UserCard(user: AdminUser, isCurrentUser: Boolean, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardOutline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .clickable(onClickLabel = "Editar cuenta", onClick = onClick)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    user.displayName + if (isCurrentUser) " (tú)" else "",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                RoleBadge(user.role)
            }
            user.healthFacility?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ActiveStatus(user.isActive)
        }
    }
}

@Composable
private fun RoleBadge(role: UserRole) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(50),
    ) {
        Text(role.displayName, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

@Composable
private fun ActiveStatus(isActive: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (isActive) Icons.Outlined.CheckCircle else Icons.Outlined.RemoveCircleOutline,
            contentDescription = null,
            tint = if (isActive) StatusGood else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            if (isActive) "Activa" else "Inactiva: no puede entrar a LUMA",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun CreateAccountNote() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(
            "Para agregar una persona, se crea su cuenta en Keycloak y se habilita en LUMA. " +
                "Aquí puedes cambiar su rol, su Puesto de Salud o desactivarla.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EditUserDialog(
    user: AdminUser,
    isCurrentUser: Boolean,
    repository: AdminUsersRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var role by remember(user.id) { mutableStateOf(user.role) }
    var facility by remember(user.id) { mutableStateOf(user.healthFacility.orEmpty()) }
    var active by remember(user.id) { mutableStateOf(user.isActive) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var catalog by remember { mutableStateOf<List<HealthFacility>>(emptyList()) }
    LaunchedEffect(Unit) {
        catalog = runCatching { withContext(Dispatchers.IO) { loadCaucaHealthFacilities(context) } }.getOrDefault(emptyList())
    }
    val needsFacility = role == UserRole.HEALTH_WORKER
    val canSave = !saving && (!needsFacility || facility.isNotBlank())

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = Color.White,
        title = { Text(user.displayName) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Rol", style = MaterialTheme.typography.titleSmall)
                UserRole.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = role == option,
                                enabled = !isCurrentUser,
                                role = Role.RadioButton,
                                onClick = { role = option },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = role == option, onClick = null, enabled = !isCurrentUser)
                        Text(option.displayName, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                if (needsFacility) {
                    FacilityPicker(facility, catalog, onChange = { facility = it.take(MAX_FACILITY_LENGTH) })
                }
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cuenta activa", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (active) "Puede entrar a LUMA" else "No podrá entrar a LUMA",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = active, onCheckedChange = { active = it }, enabled = !isCurrentUser)
                }
                if (isCurrentUser) {
                    Text(
                        "Es tu cuenta: no puedes quitarte el rol de Administrador ni desactivarla.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    saving = true
                    error = null
                    scope.launch {
                        val changes = AdminUserChanges(
                            role = role.takeIf { it != user.role },
                            healthFacility = facility.trim().takeIf { needsFacility && it != user.healthFacility },
                            isActive = active.takeIf { it != user.isActive },
                        )
                        when (val result = repository.update(user.id, changes)) {
                            is AdminUsersResult.Success -> onSaved()
                            is AdminUsersResult.Rejected -> error = result.message
                            is AdminUsersResult.Unavailable -> error = result.message
                            AdminUsersResult.Forbidden -> error = "Tu cuenta no tiene permiso de Administrador."
                            AdminUsersResult.SignInRequired -> error = "La sesión terminó. Inicia sesión de nuevo."
                        }
                        saving = false
                    }
                },
            ) { Text(if (saving) "Guardando…" else "Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancelar") } },
    )
}

/** Puesto de Salud con sugerencias del catálogo REPS del Cauca. */
@Composable
private fun FacilityPicker(value: String, catalog: List<HealthFacility>, onChange: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Puesto de Salud", style = MaterialTheme.typography.titleSmall)
        if (value.isNotBlank()) {
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        } else {
            Text("Obligatorio para el Promotor", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Buscar sede o municipio") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (query.isNotBlank()) {
            val matches = filterHealthFacilities(catalog, query).take(5)
            Column(modifier = Modifier.heightIn(max = 240.dp)) {
                matches.forEach { facility ->
                    Text(
                        facility.site,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onChange(facility.site)
                                query = ""
                            }
                            .padding(vertical = 8.dp),
                    )
                    HorizontalDivider()
                }
                if (matches.isEmpty()) {
                    Text("Sin resultados en el catálogo.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
