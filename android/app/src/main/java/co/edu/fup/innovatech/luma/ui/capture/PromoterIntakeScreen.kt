package co.edu.fup.innovatech.luma.ui.capture

import co.edu.fup.innovatech.luma.domain.model.consentSignerIssue
import co.edu.fup.innovatech.luma.ui.i18n.messageRes
import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.bleedHorizontal
import co.edu.fup.innovatech.luma.ui.components.LumaCardShape
import co.edu.fup.innovatech.luma.ui.components.lumaCard
import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import co.edu.fup.innovatech.luma.data.local.EncryptedFileStore
import co.edu.fup.innovatech.luma.data.local.HealthFacility
import co.edu.fup.innovatech.luma.data.local.RoomCaseQueue
import co.edu.fup.innovatech.luma.data.local.filterHealthFacilities
import co.edu.fup.innovatech.luma.data.local.loadCaucaHealthFacilities
import co.edu.fup.innovatech.luma.domain.model.BodyZone
import co.edu.fup.innovatech.luma.domain.model.CaseIntake
import co.edu.fup.innovatech.luma.domain.model.ConsentMethod
import co.edu.fup.innovatech.luma.domain.model.ConsentSigner
import co.edu.fup.innovatech.luma.domain.model.EvolutionUnit
import co.edu.fup.innovatech.luma.domain.model.Sex
import co.edu.fup.innovatech.luma.domain.model.evolutionForDuration
import co.edu.fup.innovatech.luma.domain.model.isValidApproximateAge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.UUID

@Composable
fun PromoterIntakeScreen(
    onComplete: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val intakeStore = remember(context) { RoomCaseQueue(context) }
    val encryptedFileStore = remember(context) { EncryptedFileStore(context) }
    val scope = rememberCoroutineScope()

    var healthFacilities by remember { mutableStateOf<List<HealthFacility>>(emptyList()) }
    var facilityLoadError by remember { mutableStateOf<String?>(null) }
    var showFacilityPicker by remember { mutableStateOf(false) }
    var facilitySearch by remember { mutableStateOf("") }

    var step by remember { mutableStateOf(IntakeStep.CONSENT) }
    var consentSigner by remember { mutableStateOf<ConsentSigner?>(null) }
    var consentAnalysis by remember { mutableStateOf(false) }
    var consentResearch by remember { mutableStateOf(false) }
    var signature by remember { mutableStateOf<ByteArray?>(null) }
    // La firma respalda las decisiones tal como estaban al firmar: si cambian, se firma de nuevo.
    var signatureVersion by remember { mutableStateOf(0) }
    fun resetSignature() {
        signature = null
        signatureVersion++
    }
    var showPrivacyNotice by remember { mutableStateOf(false) }
    var patientFullName by remember { mutableStateOf("") }
    var healthFacility by remember { mutableStateOf("") }
    var healthFacilityCode by remember { mutableStateOf<String?>(null) }
    var manualFacility by remember { mutableStateOf(false) }
    var bodyZone by remember { mutableStateOf(BodyZone.TRUNK) }
    var evolutionDurationText by remember { mutableStateOf("") }
    var evolutionDurationUnit by remember { mutableStateOf(EvolutionUnit.DAYS) }
    var ageText by remember { mutableStateOf("") }
    var ageUnit by remember { mutableStateOf(EvolutionUnit.YEARS) }
    var sex by remember { mutableStateOf(Sex.UNDISCLOSED) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    // Textos que se usan dentro de corrutinas (fuera de la composición).
    val catalogReadError = stringResource(R.string.intake_catalog_read_error)
    val catalogFormatError = stringResource(R.string.intake_catalog_format_error)
    val saveConsentError = stringResource(R.string.intake_save_consent_error)
    val encryptionError = stringResource(R.string.intake_encryption_error)
    val saveLocalError = stringResource(R.string.intake_save_local_error)
    val storageError = stringResource(R.string.intake_storage_error)
    val checkDataError = stringResource(R.string.intake_check_data_error)

    LaunchedEffect(context) {
        try {
            healthFacilities = withContext(Dispatchers.IO) {
                loadCaucaHealthFacilities(context)
            }
        } catch (error: IOException) {
            facilityLoadError = error.localizedMessage ?: catalogReadError
        } catch (error: JSONException) {
            facilityLoadError = error.localizedMessage ?: catalogFormatError
        }
    }
    val matchingHealthFacilities = remember(healthFacilities, facilitySearch) {
        filterHealthFacilities(healthFacilities, facilitySearch)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LumaHeaderTitle(
            eyebrow = stringResource(if (step == IntakeStep.CONSENT) R.string.intake_step_1 else R.string.intake_step_2),
            title = stringResource(if (step == IntakeStep.CONSENT) R.string.intake_consent_title else R.string.intake_details_title),
            modifier = Modifier.bleedHorizontal(16.dp),
            // Sin prolongación: debajo vienen campos de texto transparentes que el azul taparía.
            extendBelow = 0.dp,
            bottomPadding = 24.dp,
        )

        if (step == IntakeStep.CONSENT) {
            Card(
                shape = LumaCardShape,
                modifier = Modifier.fillMaxWidth().lumaCard(),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.intake_privacy_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.intake_privacy_summary),
                    )
                    Text(
                        stringResource(R.string.intake_privacy_voluntary),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = { showPrivacyNotice = true }) {
                        Text(stringResource(R.string.intake_privacy_read_more))
                    }
                }
            }
            Text(stringResource(R.string.intake_who_authorizes), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectionOption(
                    label = stringResource(R.string.intake_signer_self),
                    selected = consentSigner == ConsentSigner.SELF,
                    onClick = {
                        if (consentSigner != ConsentSigner.SELF) resetSignature()
                        consentSigner = ConsentSigner.SELF
                    },
                    modifier = Modifier.weight(1f),
                )
                SelectionOption(
                    label = stringResource(R.string.intake_signer_representative),
                    selected = consentSigner == ConsentSigner.LEGAL_REPRESENTATIVE,
                    onClick = {
                        if (consentSigner != ConsentSigner.LEGAL_REPRESENTATIVE) resetSignature()
                        consentSigner = ConsentSigner.LEGAL_REPRESENTATIVE
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            if (consentSigner == ConsentSigner.LEGAL_REPRESENTATIVE) {
                Text(
                    stringResource(R.string.intake_minor_explain),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            val forMinor = consentSigner == ConsentSigner.LEGAL_REPRESENTATIVE
            ConsentCheckbox(
                checked = consentAnalysis,
                onCheckedChange = { checked ->
                    consentAnalysis = checked
                    if (!checked) consentResearch = false
                    resetSignature()
                },
                label = stringResource(
                    if (forMinor) R.string.intake_consent_required_minor else R.string.intake_consent_required_self,
                ),
            )
            ConsentCheckbox(
                checked = consentResearch,
                enabled = consentAnalysis,
                onCheckedChange = { checked ->
                    consentResearch = checked
                    resetSignature()
                },
                label = stringResource(R.string.intake_consent_research),
            )
            Text(
                stringResource(
                    if (consentResearch) R.string.intake_research_withdraw else R.string.intake_research_declined,
                ),
                style = MaterialTheme.typography.bodySmall,
            )
            if (consentSigner != null && consentAnalysis) {
                Text(
                    stringResource(if (forMinor) R.string.intake_signature_representative else R.string.intake_signature_self),
                    style = MaterialTheme.typography.titleMedium,
                )
                key(signatureVersion) {
                    SignaturePad(onSignatureSaved = { signature = it })
                }
                if (signature != null) {
                    Text(stringResource(R.string.intake_signature_saved))
                }
            } else {
                Text(stringResource(R.string.intake_signature_hint))
            }
            Button(
                onClick = { step = IntakeStep.DETAILS },
                enabled = consentSigner != null && consentAnalysis && signature != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.intake_continue_details))
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.intake_decline_exit))
            }
        } else {
            OutlinedTextField(
                value = patientFullName,
                onValueChange = { patientFullName = it.take(200) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.intake_full_name)) },
                supportingText = { Text(stringResource(R.string.intake_full_name_hint)) },
                singleLine = true,
            )
            // Funciona como combo: tocar cualquier parte del campo abre la lista de sedes.
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = healthFacility,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.intake_facility)) },
                    placeholder = { Text(stringResource(R.string.intake_facility_placeholder)) },
                    trailingIcon = {
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                        )
                    },
                    readOnly = true,
                    maxLines = 3,
                )
                val chooseFacilityLabel = stringResource(R.string.intake_facility_choose)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            role = Role.DropdownList,
                            onClickLabel = chooseFacilityLabel,
                            onClick = {
                                facilitySearch = ""
                                showFacilityPicker = true
                            },
                        ),
                )
            }
            if (manualFacility) {
                OutlinedTextField(
                    value = healthFacility,
                    onValueChange = { healthFacility = it.take(250) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.intake_facility_name)) },
                    singleLine = true,
                )
            }
            facilityLoadError?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Text(
                if (healthFacilities.isEmpty()) {
                    stringResource(R.string.intake_catalog_source)
                } else {
                    stringResource(R.string.intake_catalog_count, healthFacilities.count { !it.isLocalAlias })
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.intake_body_zone),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    BodyZoneSelector(
                        selected = bodyZone,
                        onSelected = { bodyZone = it },
                    )
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(R.string.intake_evolution), style = MaterialTheme.typography.titleMedium)
                    val durationAmount = evolutionDurationText.toIntOrNull()
                        ?.takeIf { it in 1..9999 }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = evolutionDurationText,
                            onValueChange = { value ->
                                if (value.length <= 4 && value.all { it in '0'..'9' }) {
                                    evolutionDurationText = value
                                }
                            },
                            modifier = Modifier.weight(1f),
                            label = { Text(stringResource(R.string.intake_duration)) },
                            placeholder = { Text(stringResource(R.string.intake_example)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = evolutionDurationText.isNotEmpty() && durationAmount == null,
                            supportingText = {
                                if (evolutionDurationText.isNotEmpty() && durationAmount == null) {
                                    Text(stringResource(R.string.intake_duration_error))
                                }
                            },
                        )
                        EvolutionUnitSelector(
                            selected = evolutionDurationUnit,
                            onSelected = { evolutionDurationUnit = it },
                        )
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(R.string.intake_age), style = MaterialTheme.typography.titleMedium)
                    val ageValue = ageText.toIntOrNull()
                        ?.takeIf { isValidApproximateAge(it, ageUnit) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { value ->
                                if (value.length <= 5 && value.all { it in '0'..'9' }) {
                                    ageText = value
                                }
                            },
                            modifier = Modifier.weight(1f),
                            label = { Text(stringResource(R.string.intake_age)) },
                            placeholder = { Text(stringResource(R.string.intake_example)) },
                            supportingText = if (ageText.isNotEmpty() && ageValue == null) {
                                { Text(stringResource(R.string.intake_age_error)) }
                            } else {
                                null
                            },
                            isError = ageText.isNotEmpty() && ageValue == null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                        )
                        EvolutionUnitSelector(
                            selected = ageUnit,
                            onSelected = { ageUnit = it },
                        )
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(R.string.intake_sex), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectionOption(
                            label = Sex.FEMALE.label(),
                            selected = sex == Sex.FEMALE,
                            onClick = { sex = Sex.FEMALE },
                            modifier = Modifier.weight(1f),
                        )
                        SelectionOption(
                            label = Sex.MALE.label(),
                            selected = sex == Sex.MALE,
                            onClick = { sex = Sex.MALE },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    SelectionOption(
                        label = Sex.UNDISCLOSED.label(),
                        selected = sex == Sex.UNDISCLOSED,
                        onClick = { sex = Sex.UNDISCLOSED },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            val exactEvolutionAmount = evolutionDurationText.toIntOrNull()
                ?.takeIf { it in 1..9999 }
            val exactAgeAmount = ageText.toIntOrNull()
                ?.takeIf { isValidApproximateAge(it, ageUnit) }
            val signerMismatch = exactAgeAmount?.let { age ->
                consentSigner?.let { consentSignerIssue(it, age, ageUnit) }
            }
            signerMismatch?.let {
                Text(
                    stringResource(R.string.intake_signer_fix, stringResource(it.messageRes())),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    scope.launch {
                        saving = true
                        saveError = null
                        val intakeId = UUID.randomUUID().toString()
                        var encryptedSignaturePath: String? = null
                        try {
                            val signatureBytes = requireNotNull(signature)
                            encryptedSignaturePath = withContext(Dispatchers.IO) {
                                encryptedFileStore.encrypt("signature_$intakeId", signatureBytes)
                            }
                            val intake = CaseIntake(
                                id = intakeId,
                                healthFacility = healthFacility.trim(),
                                bodyZone = bodyZone,
                                evolution = evolutionForDuration(
                                    requireNotNull(exactEvolutionAmount),
                                    evolutionDurationUnit,
                                ),
                                approxAge = requireNotNull(exactAgeAmount),
                                approxAgeUnit = ageUnit,
                                sex = sex,
                                consentAnalysis = true,
                                consentResearch = consentResearch,
                                consentMethod = ConsentMethod.SIGNATURE,
                                consentSigner = consentSigner,
                                witnessName = null,
                                signatureEvidencePath = encryptedSignaturePath,
                                consentRecordedAt = System.currentTimeMillis(),
                                healthFacilityCode = healthFacilityCode,
                                evolutionAmount = requireNotNull(exactEvolutionAmount),
                                evolutionUnit = evolutionDurationUnit,
                            )
                            intakeStore.save(intake, patientFullName.trim())
                            onComplete(intakeId)
                        } catch (error: IOException) {
                            encryptedSignaturePath?.let { encryptedFileStore.delete(it) }
                            saveError = error.localizedMessage ?: saveConsentError
                        } catch (error: GeneralSecurityException) {
                            encryptedSignaturePath?.let { encryptedFileStore.delete(it) }
                            saveError = error.localizedMessage ?: encryptionError
                        } catch (error: SQLiteException) {
                            encryptedSignaturePath?.let { encryptedFileStore.delete(it) }
                            saveError = error.localizedMessage ?: saveLocalError
                        } catch (error: IllegalStateException) {
                            encryptedSignaturePath?.let { encryptedFileStore.delete(it) }
                            saveError = error.localizedMessage ?: storageError
                        } catch (error: IllegalArgumentException) {
                            encryptedSignaturePath?.let { encryptedFileStore.delete(it) }
                            saveError = error.localizedMessage ?: checkDataError
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = !saving &&
                    consentSigner != null &&
                    signerMismatch == null &&
                    patientFullName.isNotBlank() &&
                    healthFacility.isNotBlank() &&
                    exactAgeAmount != null &&
                    exactEvolutionAmount != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (saving) {
                    CircularProgressIndicator()
                } else {
                    Text(stringResource(R.string.intake_save_continue))
                }
            }
            OutlinedButton(
                onClick = { step = IntakeStep.CONSENT },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.intake_back_consent))
            }
        }
    }

    if (showPrivacyNotice) {
        PrivacyNoticeDialog(onDismiss = { showPrivacyNotice = false })
    }

    if (showFacilityPicker) {
        AlertDialog(
            onDismissRequest = { showFacilityPicker = false },
            containerColor = Color.White,
            title = { Text(stringResource(R.string.intake_facility_dialog)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = facilitySearch,
                        onValueChange = { facilitySearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.intake_facility_search)) },
                        singleLine = true,
                    )
                    when {
                        facilityLoadError != null -> Text(
                            facilityLoadError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                        )
                        healthFacilities.isEmpty() -> Text(stringResource(R.string.intake_catalog_loading))
                        matchingHealthFacilities.isEmpty() -> Text(stringResource(R.string.intake_facility_none))
                        else -> LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 400.dp),
                        ) {
                            items(
                                matchingHealthFacilities,
                                key = { facility ->
                                    facility.code
                                        ?: "local:${facility.providerCode}:${facility.site}"
                                },
                            ) { facility ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            role = Role.Button,
                                            onClick = {
                                                healthFacility =
                                                    "${facility.provider} — ${facility.site}"
                                                healthFacilityCode =
                                                    facility.code ?: facility.providerCode
                                                manualFacility = false
                                                showFacilityPicker = false
                                            },
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    horizontalAlignment = Alignment.Start,
                                ) {
                                    Text(
                                        facility.site,
                                        modifier = Modifier.fillMaxWidth(),
                                        style = MaterialTheme.typography.titleSmall,
                                        textAlign = TextAlign.Start,
                                    )
                                    Text(
                                        facility.provider,
                                        modifier = Modifier.fillMaxWidth(),
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Start,
                                    )
                                    Text(
                                        if (facility.code == null) {
                                            stringResource(R.string.intake_provider_code, facility.providerCode)
                                        } else {
                                            stringResource(R.string.intake_site_code, facility.code, facility.providerCode)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = TextAlign.Start,
                                    )
                                    if (facility.isLocalAlias) {
                                        Text(
                                            stringResource(R.string.intake_local_alias),
                                            modifier = Modifier.fillMaxWidth(),
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Start,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            healthFacility = ""
                            healthFacilityCode = null
                            manualFacility = true
                            showFacilityPicker = false
                        },
                    ) {
                        Text(stringResource(R.string.intake_facility_manual))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFacilityPicker = false }) {
                    Text(stringResource(R.string.intake_close))
                }
            },
        )
    }
}

@Composable
private fun ConsentCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    enabled: Boolean = true,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        Text(
            label,
            color = if (enabled) Color.Unspecified else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        )
    }
}

@Composable
private fun PrivacyNoticeDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(stringResource(R.string.privacy_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PRIVACY_NOTICE_SECTIONS.forEach { (title, body) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    stringResource(R.string.privacy_version_note, CaseIntake.CONSENT_TEXT_VERSION),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.privacy_understood)) }
        },
    )
}

/** Aviso de privacidad (Ley 1581 de 2012, art. 12; Decreto 1377 de 2013). */
internal val PRIVACY_NOTICE_SECTIONS: List<Pair<Int, Int>> = listOf(
    R.string.privacy_purpose_title to R.string.privacy_purpose_body,
    R.string.privacy_ai_title to R.string.privacy_ai_body,
    R.string.privacy_data_title to R.string.privacy_data_body,
    R.string.privacy_access_title to R.string.privacy_access_body,
    R.string.privacy_sensitive_title to R.string.privacy_sensitive_body,
    R.string.privacy_minors_title to R.string.privacy_minors_body,
    R.string.privacy_retention_title to R.string.privacy_retention_body,
    R.string.privacy_withdraw_title to R.string.privacy_withdraw_body,
    R.string.privacy_rights_title to R.string.privacy_rights_body,
    R.string.privacy_pending_title to R.string.privacy_pending_body,
)

@Composable
private fun BodyZoneSelector(
    selected: BodyZone,
    onSelected: (BodyZone) -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(40.dp))
                BodyZoneShape(
                    zone = BodyZone.RIGHT_ARM,
                    selected = selected,
                    onSelected = onSelected,
                    width = 30.dp,
                    height = 88.dp,
                    shape = RoundedCornerShape(14.dp),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BodyZoneShape(
                    zone = BodyZone.HEAD_NECK,
                    selected = selected,
                    onSelected = onSelected,
                    width = 40.dp,
                    height = 40.dp,
                    shape = CircleShape,
                )
                BodyZoneShape(
                    zone = BodyZone.TRUNK,
                    selected = selected,
                    onSelected = onSelected,
                    width = 72.dp,
                    height = 76.dp,
                    shape = RoundedCornerShape(18.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BodyZoneShape(
                        zone = BodyZone.RIGHT_LEG,
                        selected = selected,
                        onSelected = onSelected,
                        width = 30.dp,
                        height = 66.dp,
                        shape = RoundedCornerShape(12.dp),
                    )
                    BodyZoneShape(
                        zone = BodyZone.LEFT_LEG,
                        selected = selected,
                        onSelected = onSelected,
                        width = 30.dp,
                        height = 66.dp,
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(40.dp))
                BodyZoneShape(
                    zone = BodyZone.LEFT_ARM,
                    selected = selected,
                    onSelected = onSelected,
                    width = 30.dp,
                    height = 88.dp,
                    shape = RoundedCornerShape(14.dp),
                )
            }
        }
        Text(
            stringResource(R.string.intake_body_zone_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            selected.label(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun BodyZoneShape(
    zone: BodyZone,
    selected: BodyZone,
    onSelected: (BodyZone) -> Unit,
    width: Dp,
    height: Dp,
    shape: Shape,
) {
    val isSelected = zone == selected
    val zoneLabel = zone.label()
    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            )
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                },
                shape = shape,
            )
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = { onSelected(zone) },
            )
            .semantics { contentDescription = zoneLabel },
    )
}

@Composable
private fun SelectionOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                },
                shape = shape,
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = label }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SignaturePad(onSignatureSaved: (ByteArray?) -> Unit) {
    var strokes by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.intake_signature_pad_title))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clipToBounds()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = {
                            if (isInsideSignatureCanvas(it, canvasSize)) {
                                onSignatureSaved(null)
                                currentStroke = listOf(it)
                            }
                        },
                        onDragEnd = {
                            if (currentStroke.isNotEmpty()) strokes = strokes + listOf(currentStroke)
                            currentStroke = emptyList()
                        },
                        onDragCancel = { currentStroke = emptyList() },
                    ) { change, _ ->
                        change.consume()
                        if (isInsideSignatureCanvas(change.position, canvasSize)) {
                            currentStroke = if (currentStroke.isEmpty()) {
                                listOf(change.position)
                            } else {
                                currentStroke + change.position
                            }
                        } else if (currentStroke.isNotEmpty()) {
                            strokes = strokes + listOf(currentStroke)
                            currentStroke = emptyList()
                        }
                    }
                },
        ) {
            (strokes + listOf(currentStroke)).filter { it.isNotEmpty() }.forEach { points ->
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                    path = path,
                    color = Color.Black,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                )
                if (points.size == 1) {
                    drawCircle(Color.Black, radius = 2.dp.toPx(), center = points.first())
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = {
                    strokes = emptyList()
                    currentStroke = emptyList()
                    onSignatureSaved(null)
                },
            ) {
                Text(stringResource(R.string.intake_signature_clear))
            }
            Button(
                onClick = {
                    val png = signaturePng(strokes, canvasSize)
                    onSignatureSaved(png)
                },
                enabled = strokes.isNotEmpty() && canvasSize.width > 0 && canvasSize.height > 0,
            ) {
                Text(stringResource(R.string.intake_signature_use))
            }
        }
    }
}

internal fun isInsideSignatureCanvas(point: Offset, size: IntSize): Boolean =
    size.width > 0 &&
        size.height > 0 &&
        point.x >= 0f &&
        point.y >= 0f &&
        point.x < size.width.toFloat() &&
        point.y < size.height.toFloat()

private fun signaturePng(strokes: List<List<Offset>>, size: IntSize): ByteArray {
    val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
    try {
        val canvas = AndroidCanvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        strokes.forEach { points ->
            if (points.isEmpty()) return@forEach
            val path = AndroidPath().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            canvas.drawPath(path, paint)
            if (points.size == 1) canvas.drawCircle(points.first().x, points.first().y, 2f, paint)
        }
        return ByteArrayOutputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                "No se pudo codificar la firma"
            }
            output.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}

private enum class IntakeStep {
    CONSENT,
    DETAILS,
}

@Composable
private fun EvolutionUnitSelector(
    selected: EvolutionUnit,
    onSelected: (EvolutionUnit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.width(112.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(selected.label(), maxLines = 1)
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.intake_show_units),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(surfaceContainer = Color.White),
        ) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                EvolutionUnit.values().forEach { unit ->
                    DropdownMenuItem(
                        text = { Text(unit.label()) },
                        onClick = {
                            onSelected(unit)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BodyZone.label() = stringResource(labelRes())

@Composable
private fun EvolutionUnit.label() = stringResource(labelRes())

@Composable
private fun Sex.label() = stringResource(
    when (this) {
        Sex.FEMALE -> R.string.sex_female
        Sex.MALE -> R.string.sex_male
        Sex.UNDISCLOSED -> R.string.intake_sex_undisclosed
    },
)
