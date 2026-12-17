package co.edu.fup.innovatech.luma.ui.admin

import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import androidx.annotation.StringRes
import androidx.compose.ui.res.pluralStringResource
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import co.edu.fup.innovatech.luma.ui.components.LumaCard
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import co.edu.fup.innovatech.luma.ui.components.LumaSectionTitle
import co.edu.fup.innovatech.luma.ui.components.LumaTag
import co.edu.fup.innovatech.luma.ui.components.LumaInfoNote
import co.edu.fup.innovatech.luma.ui.components.LumaPrimaryButton
import co.edu.fup.innovatech.luma.ui.components.LumaSecondaryButton
import co.edu.fup.innovatech.luma.ui.components.pullUp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import co.edu.fup.innovatech.luma.ui.promoter.initials
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.bleedHorizontal
import co.edu.fup.innovatech.luma.ui.components.LumaCardShape
import co.edu.fup.innovatech.luma.ui.components.lumaCard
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
    data class Message(@StringRes val text: Int, val canRetry: Boolean, val httpCode: Int? = null) : UsersState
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
            state = UsersState.Message(R.string.admin_error_api_not_configured_users, false)
            return@LaunchedEffect
        }
        state = UsersState.Loading
        state = when (val result = repository.users()) {
            is AdminUsersResult.Success -> UsersState.Loaded(result.value)
            AdminUsersResult.SignInRequired -> UsersState.Message(R.string.admin_error_sign_in_users, canRetry = false)
            AdminUsersResult.Forbidden -> UsersState.Message(R.string.admin_error_not_admin, false)
            is AdminUsersResult.Rejected -> UsersState.Message(result.message, true)
            is AdminUsersResult.Unavailable -> UsersState.Message(result.message, true, result.httpCode)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LumaHeaderTitle(
            title = stringResource(R.string.users_title),
            modifier = Modifier.bleedHorizontal(20.dp),
            extendBelow = 40.dp,
            bottomPadding = 44.dp,
        )

        when (val current = state) {
            UsersState.Loading -> LumaCard(modifier = Modifier.pullUp(44.dp)) {
                CircularProgressIndicator(color = LumaPalette.Navy, modifier = Modifier.size(28.dp))
            }
            is UsersState.Message -> {
                LumaCard(modifier = Modifier.pullUp(44.dp)) {
                    Text(
                        current.httpCode?.let { stringResource(current.text, it) } ?: stringResource(current.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumaPalette.Muted,
                    )
                    if (current.canRetry) {
                        LumaPrimaryButton(stringResource(R.string.admin_retry), onClick = { reloads++ }, height = 46.dp)
                    }
                }
            }
            is UsersState.Loaded -> {
                val matches = searchUsers(current.users, roleFilter, query)
                val visible = if (query.isBlank() && !showAll) matches.take(RECENT_USERS) else matches
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.users_search), color = LumaPalette.Muted) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = LumaPalette.Muted) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.users_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = LumaPalette.Navy.copy(alpha = 0.4f),
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = LumaPalette.Navy,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pullUp(44.dp)
                        .lumaCard(RoundedCornerShape(18.dp)),
                )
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
                    )
                    Spacer(Modifier.weight(1f))
                    UserCounts(current.users)
                }
                LumaSectionTitle(
                    when {
                        query.isNotBlank() -> stringResource(
                            R.string.users_results_for,
                            pluralStringResource(R.plurals.count_results, matches.size, matches.size),
                            query.trim(),
                        )
                        showAll || matches.size <= RECENT_USERS -> stringResource(R.string.users_accounts)
                        else -> stringResource(R.string.users_recent_accounts)
                    },
                )
                visible.forEach { user ->
                    UserCard(user, isCurrentUser = user.id == currentUserId, onClick = { editing = user })
                }
                if (matches.isEmpty()) {
                    Text(
                        stringResource(if (query.isNotBlank()) R.string.users_none_with_name else R.string.users_none_with_role),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumaPalette.Muted,
                    )
                }
                if (query.isBlank() && matches.size > RECENT_USERS) {
                    TextButton(onClick = { showAll = !showAll }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(
                            if (showAll) {
                                stringResource(R.string.users_show_recent, RECENT_USERS)
                            } else {
                                stringResource(R.string.users_show_all, matches.size)
                            },
                            color = LumaPalette.Navy,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                CreateAccountNote()
                LumaSecondaryButton(stringResource(R.string.admin_refresh), onClick = { reloads++ }, height = 46.dp, modifier = Modifier.fillMaxWidth())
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
    val roleName = selected?.let { stringResource(it.labelRes()) } ?: stringResource(R.string.users_all)
    val roleDescription = stringResource(R.string.users_role_filter_description, roleName)
    Box(modifier = modifier) {
        Surface(
            onClick = { open = true },
            shape = RoundedCornerShape(50),
            color = Color.White,
            contentColor = LumaPalette.Navy,
            border = BorderStroke(1.dp, LumaPalette.Outline),
            shadowElevation = 1.dp,
            modifier = Modifier.semantics {
                contentDescription = roleDescription
            },
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.users_role_filter, roleName),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Color.White) {
            DropdownMenuItem(text = { Text(stringResource(R.string.users_all)) }, onClick = { open = false; onSelect(null) })
            UserRole.entries.forEach { role ->
                DropdownMenuItem(text = { Text(stringResource(role.labelRes())) }, onClick = { open = false; onSelect(role) })
            }
        }
    }
}

@Composable
private fun UserCounts(users: List<AdminUser>, modifier: Modifier = Modifier) {
    val active = users.count { it.isActive }
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Text(
            pluralStringResource(R.plurals.count_accounts, users.size, users.size),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = LumaPalette.Navy,
        )
        Text(
            pluralStringResource(R.plurals.count_active, active, active) + " · " +
                pluralStringResource(R.plurals.count_inactive, users.size - active, users.size - active),
            style = MaterialTheme.typography.bodySmall,
            color = LumaPalette.Muted,
        )
    }
}

@Composable
private fun UserCard(user: AdminUser, isCurrentUser: Boolean, onClick: () -> Unit) {
    val editLabel = stringResource(R.string.users_edit_account)
    Card(
        shape = LumaCardShape,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().lumaCard(),
    ) {
        Row(
            modifier = Modifier
                .clickable(onClickLabel = editLabel, onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier.size(46.dp).background(LumaPalette.SoftNavy, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    initials(user.displayName),
                    color = LumaPalette.Navy,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isCurrentUser) stringResource(R.string.users_you, user.displayName) else user.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LumaPalette.Navy,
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
                        color = LumaPalette.Muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                ActiveStatus(user.isActive)
            }
        }
    }
}

@Composable
private fun RoleBadge(role: UserRole) {
    LumaTag(stringResource(role.labelRes()))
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
            stringResource(if (isActive) R.string.users_active else R.string.users_inactive),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) StatusGood else LumaPalette.Muted,
        )
    }
}

@Composable
private fun CreateAccountNote() {
    LumaInfoNote(
        stringResource(R.string.users_create_note),
    )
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
    // Textos que se usan dentro de la corrutina de guardado.
    val resources = LocalContext.current.resources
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
                Text(stringResource(R.string.users_role), style = MaterialTheme.typography.titleSmall)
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
                        Text(stringResource(option.labelRes()), modifier = Modifier.padding(start = 8.dp))
                    }
                }
                if (needsFacility) {
                    FacilityPicker(facility, catalog, onChange = { facility = it.take(MAX_FACILITY_LENGTH) })
                }
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.users_account_active), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(if (active) R.string.users_can_sign_in else R.string.users_cannot_sign_in),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = active, onCheckedChange = { active = it }, enabled = !isCurrentUser)
                }
                if (isCurrentUser) {
                    Text(
                        stringResource(R.string.users_own_account),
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
                            is AdminUsersResult.Rejected -> error = resources.getString(result.message)
                            is AdminUsersResult.Unavailable -> error = result.httpCode
                                ?.let { resources.getString(result.message, it) }
                                ?: resources.getString(result.message)
                            AdminUsersResult.Forbidden -> error = resources.getString(R.string.admin_error_not_admin_short)
                            AdminUsersResult.SignInRequired -> error = resources.getString(R.string.admin_error_session_ended)
                        }
                        saving = false
                    }
                },
            ) { Text(stringResource(if (saving) R.string.users_saving else R.string.users_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.admin_cancel)) } },
    )
}

/** Puesto de Salud con sugerencias del catálogo REPS del Cauca. */
@Composable
private fun FacilityPicker(value: String, catalog: List<HealthFacility>, onChange: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.users_site), style = MaterialTheme.typography.titleSmall)
        if (value.isNotBlank()) {
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        } else {
            Text(stringResource(R.string.users_site_required), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.users_site_search)) },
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
                    Text(stringResource(R.string.users_site_none), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
