package co.edu.fup.innovatech.luma.ui.capture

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
import co.edu.fup.innovatech.luma.domain.model.consentSignerMismatch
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

    LaunchedEffect(context) {
        try {
            healthFacilities = withContext(Dispatchers.IO) {
                loadCaucaHealthFacilities(context)
            }
        } catch (error: IOException) {
            facilityLoadError = error.localizedMessage ?: "No se pudo leer el catálogo REPS."
        } catch (error: JSONException) {
            facilityLoadError = error.localizedMessage ?: "El catálogo REPS no tiene un formato válido."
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
            eyebrow = if (step == IntakeStep.CONSENT) "Paso 1 de 2" else "Paso 2 de 2",
            title = if (step == IntakeStep.CONSENT) "Consentimiento (F1.2)" else "Datos del caso (F1.3)",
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
                        "Aviso de privacidad",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "Este registro incluye nombre completo, imagen de la lesión e " +
                            "información de salud, que son datos sensibles. Se usan para " +
                            "registrar el caso y para que un dermatólogo lo revise. LUMA no " +
                            "reemplaza un diagnóstico médico ni una remisión.",
                    )
                    Text(
                        "Responder sobre datos sensibles es voluntario. Si no autoriza, " +
                            "no se registra el caso en LUMA y puede consultar igual a su " +
                            "médico en el puesto de salud.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = { showPrivacyNotice = true }) {
                        Text("Leer finalidades, derechos y tratamiento")
                    }
                }
            }
            Text("¿Quién autoriza?", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectionOption(
                    label = "La persona (18 años o más)",
                    selected = consentSigner == ConsentSigner.SELF,
                    onClick = {
                        if (consentSigner != ConsentSigner.SELF) resetSignature()
                        consentSigner = ConsentSigner.SELF
                    },
                    modifier = Modifier.weight(1f),
                )
                SelectionOption(
                    label = "Representante legal (menor de 18)",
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
                    "Explique al niño, niña o adolescente para qué es el registro, en palabras " +
                        "que entienda, y tenga en cuenta su opinión antes de firmar.",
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
                label = "Obligatoria · Autorizo el tratamiento de " +
                    (if (forMinor) "los datos personales y de salud de la persona que represento" else "mis datos personales y de salud") +
                    ", incluido el nombre completo, para registrar este caso y que un " +
                    "dermatólogo lo revise.",
            )
            ConsentCheckbox(
                checked = consentResearch,
                enabled = consentAnalysis,
                onCheckedChange = { checked ->
                    consentResearch = checked
                    resetSignature()
                },
                label = "Opcional · Autorizo que la imagen y los datos del caso, sin " +
                    "nombre ni firma, se conserven y usen para entrenar y mejorar la " +
                    "inteligencia artificial de LUMA y para investigación en salud.",
            )
            Text(
                if (consentResearch) {
                    "Puede retirar esta autorización cuando quiera: el caso saldrá de los " +
                        "próximos entrenamientos."
                } else {
                    "Si no marca la opción, el caso se atiende igual y la foto se borra " +
                        "después de la revisión del dermatólogo."
                },
                style = MaterialTheme.typography.bodySmall,
            )
            if (consentSigner != null && consentAnalysis) {
                Text(
                    if (forMinor) "Firma del representante legal" else "Firma de la persona",
                    style = MaterialTheme.typography.titleMedium,
                )
                key(signatureVersion) {
                    SignaturePad(onSignatureSaved = { signature = it })
                }
                if (signature != null) {
                    Text("Firma guardada en este formulario.")
                }
            } else {
                Text("Elija quién autoriza y marque la autorización obligatoria para habilitar la firma.")
            }
            Button(
                onClick = { step = IntakeStep.DETAILS },
                enabled = consentSigner != null && consentAnalysis && signature != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Continuar a datos del caso")
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("No autorizo y salir")
            }
        } else {
            OutlinedTextField(
                value = patientFullName,
                onValueChange = { patientFullName = it.take(200) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nombre completo de la persona") },
                supportingText = { Text("Dato privado, almacenado solo en el dispositivo.") },
                singleLine = true,
            )
            // Funciona como combo: tocar cualquier parte del campo abre la lista de sedes.
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = healthFacility,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Centro de salud público (E.S.E.)") },
                    placeholder = { Text("Selecciona una sede") },
                    trailingIcon = {
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                        )
                    },
                    readOnly = true,
                    maxLines = 3,
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            role = Role.DropdownList,
                            onClickLabel = "Elegir centro de salud",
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
                    label = { Text("Nombre de la sede") },
                    singleLine = true,
                )
            }
            facilityLoadError?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Text(
                if (healthFacilities.isEmpty()) {
                    "Catálogo oficial REPS MinSalud (datos.gov.co/d/c36g-9fc2); " +
                        "corte 12/03/2026."
                } else {
                    "REPS MinSalud (datos.gov.co/d/c36g-9fc2): " +
                        "${healthFacilities.count { !it.isLocalAlias }} " +
                        "sedes públicas E.S.E. del Cauca; corte 12/03/2026."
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
                        "Zona del cuerpo",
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
                    Text("Tiempo de evolución", style = MaterialTheme.typography.titleMedium)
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
                            label = { Text("Duración exacta") },
                            placeholder = { Text("Ej. 58") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = evolutionDurationText.isNotEmpty() && durationAmount == null,
                            supportingText = {
                                if (evolutionDurationText.isNotEmpty() && durationAmount == null) {
                                    Text("Ingresa una cantidad entre 1 y 9999.")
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
                    Text("Edad aproximada", style = MaterialTheme.typography.titleMedium)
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
                            label = { Text("Edad aproximada") },
                            placeholder = { Text("Ej. 58") },
                            supportingText = if (ageText.isNotEmpty() && ageValue == null) {
                                { Text("Debe ser equivalente a 110 años o menos.") }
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
                    Text("Sexo", style = MaterialTheme.typography.titleMedium)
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
                consentSigner?.let { consentSignerMismatch(it, age, ageUnit) }
            }
            signerMismatch?.let {
                Text(
                    "$it Vuelva al consentimiento para corregirlo.",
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
                            saveError = error.localizedMessage ?: "No se pudo guardar el consentimiento."
                        } catch (error: GeneralSecurityException) {
                            encryptedSignaturePath?.let { encryptedFileStore.delete(it) }
                            saveError = error.localizedMessage ?: "Falló el cifrado del consentimiento."
                        } catch (error: SQLiteException) {
                            encryptedSignaturePath?.let { encryptedFileStore.delete(it) }
                            saveError = error.localizedMessage ?: "No se pudo guardar el caso localmente."
                        } catch (error: IllegalStateException) {
                            encryptedSignaturePath?.let { encryptedFileStore.delete(it) }
                            saveError = error.localizedMessage ?: "No se pudo abrir el almacenamiento cifrado."
                        } catch (error: IllegalArgumentException) {
                            encryptedSignaturePath?.let { encryptedFileStore.delete(it) }
                            saveError = error.localizedMessage ?: "Revisa los datos ingresados."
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
                    Text("Guardar y continuar")
                }
            }
            OutlinedButton(
                onClick = { step = IntakeStep.CONSENT },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Volver al consentimiento")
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
            title = { Text("Sedes públicas E.S.E. del Cauca") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = facilitySearch,
                        onValueChange = { facilitySearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Buscar sede, E.S.E. o código REPS") },
                        singleLine = true,
                    )
                    when {
                        facilityLoadError != null -> Text(
                            facilityLoadError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                        )
                        healthFacilities.isEmpty() -> Text("Cargando catálogo REPS…")
                        matchingHealthFacilities.isEmpty() -> Text("No se encontraron sedes.")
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
                                            "Código REPS del prestador ${facility.providerCode}"
                                        } else {
                                            "Código REPS sede ${facility.code} · " +
                                                "prestador ${facility.providerCode}"
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = TextAlign.Start,
                                    )
                                    if (facility.isLocalAlias) {
                                        Text(
                                            "Alias local: REPS identifica a la E.S.E., " +
                                                "no una sede con este nombre.",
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
                        Text("No aparece: escribir otra sede")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFacilityPicker = false }) {
                    Text("Cerrar")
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
        title = { Text("Tratamiento de datos personales") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PRIVACY_NOTICE_SECTIONS.forEach { (title, body) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(body, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    "Texto de consentimiento ${CaseIntake.CONSENT_TEXT_VERSION}. Borrador " +
                        "funcional basado en la Ley 1581 de 2012 y el Decreto 1377 de 2013 " +
                        "(compilado en el Decreto 1074 de 2015). Debe ser revisado y aprobado " +
                        "por la institución, su responsable de protección de datos y el comité " +
                        "de ética antes de usarlo con personas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Entendido") }
        },
    )
}

/** Aviso de privacidad (Ley 1581 de 2012, art. 12; Decreto 1377 de 2013). */
internal val PRIVACY_NOTICE_SECTIONS: List<Pair<String, String>> = listOf(
    "Para qué se usan los datos (obligatorio)" to
        "Registrar el caso, analizar la imagen con la inteligencia artificial del teléfono " +
        "como apoyo, que un dermatólogo lo revise y que el promotor de salud pueda buscar " +
        "a la persona y orientarla a consulta con su médico general. LUMA no emite " +
        "diagnósticos, fórmulas ni remisiones: esas decisiones las toma el médico.",
    "Uso para inteligencia artificial e investigación (opcional)" to
        "Solo si se autoriza aparte: conservar la imagen y los datos del caso, sin nombre ni " +
        "firma, para entrenar, evaluar y mejorar los modelos de LUMA, y para investigación en " +
        "salud aprobada por un comité de ética. Si no se autoriza, el caso se atiende igual.",
    "Qué datos se recogen" to
        "Nombre completo, firma, sede de salud, zona del cuerpo, tiempo de evolución, edad " +
        "aproximada, sexo, imagen de la lesión y resultado del análisis. La información de " +
        "salud y la imagen son datos sensibles.",
    "Quién ve cada dato" to
        "El nombre se guarda solo en el teléfono del promotor, cifrado, y nunca se envía al " +
        "servidor. El dermatólogo ve el caso sin nombre ni firma. La firma se guarda aparte y " +
        "solo la consulta el administrador para comprobar la autorización. Los conjuntos de " +
        "entrenamiento nunca incluyen nombre ni firma.",
    "Datos sensibles: respuesta voluntaria" to
        "Nadie está obligado a autorizar el tratamiento de datos sensibles ni a responder " +
        "preguntas sobre ellos. Negarse no afecta la atención en salud.",
    "Niñas, niños y adolescentes" to
        "Si la persona es menor de 18 años, autoriza y firma su madre, padre o representante " +
        "legal, después de explicarle el registro y tener en cuenta su opinión. Sus datos se " +
        "tratan respetando su interés superior y sus derechos fundamentales.",
    "Cuánto tiempo se conservan" to
        "Sin autorización para inteligencia artificial, la foto se borra después de la " +
        "revisión del dermatólogo. Con autorización, se conserva mientras dure su uso para " +
        "entrenamiento e investigación o hasta que se retire la autorización.",
    "Retirar la autorización" to
        "Se puede retirar en cualquier momento. El caso sale de los próximos entrenamientos " +
        "y conjuntos de datos; un modelo ya entrenado no puede olvidar lo aprendido, pero no " +
        "guarda las imágenes del caso. Ninguna decisión sobre la " +
        "salud de la persona la toma la inteligencia artificial por sí sola.",
    "Derechos" to
        "Conocer, actualizar y rectificar los datos; pedir prueba de la autorización; saber " +
        "cómo se usaron; retirar la autorización o pedir la supresión cuando proceda; y " +
        "presentar quejas ante la Superintendencia de Industria y Comercio.",
    "Pendiente de definir por la institución" to
        "Responsable del tratamiento y canal para ejercer los derechos; región de Huawei " +
        "Cloud donde se guardan y procesan los datos (si es fuera de Colombia, se informará " +
        "la transferencia internacional); tiempos exactos de conservación.",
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
            "Toca la zona donde se encuentra la lesión",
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
            .semantics { contentDescription = zone.label() },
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
        Text("Firma del paciente")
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
                Text("Limpiar")
            }
            Button(
                onClick = {
                    val png = signaturePng(strokes, canvasSize)
                    onSignatureSaved(png)
                },
                enabled = strokes.isNotEmpty() && canvasSize.width > 0 && canvasSize.height > 0,
            ) {
                Text("Usar firma")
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
                    contentDescription = "Mostrar unidades",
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

private fun BodyZone.label() = when (this) {
    BodyZone.HEAD_NECK -> "Cabeza y cuello"
    BodyZone.TRUNK -> "Tronco"
    BodyZone.RIGHT_ARM -> "Brazo derecho"
    BodyZone.LEFT_ARM -> "Brazo izquierdo"
    BodyZone.RIGHT_LEG -> "Pierna derecha"
    BodyZone.LEFT_LEG -> "Pierna izquierda"
}

private fun EvolutionUnit.label() = when (this) {
    EvolutionUnit.DAYS -> "Días"
    EvolutionUnit.WEEKS -> "Semanas"
    EvolutionUnit.MONTHS -> "Meses"
    EvolutionUnit.YEARS -> "Años"
}

private fun Sex.label() = when (this) {
    Sex.FEMALE -> "Femenino"
    Sex.MALE -> "Masculino"
    Sex.UNDISCLOSED -> "Prefiere no decirlo"
}
