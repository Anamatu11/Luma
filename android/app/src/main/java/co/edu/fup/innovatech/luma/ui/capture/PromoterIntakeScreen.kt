package co.edu.fup.innovatech.luma.ui.capture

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
    var consentAnalysis by remember { mutableStateOf(false) }
    var signature by remember { mutableStateOf<ByteArray?>(null) }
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
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = if (step == IntakeStep.CONSENT) "Consentimiento (F1.2)" else "Datos del caso (F1.3)",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = if (step == IntakeStep.CONSENT) "Paso 1 de 2" else "Paso 2 de 2",
            style = MaterialTheme.typography.labelLarge,
        )

        if (step == IntakeStep.CONSENT) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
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
                        "Este registro incluye nombre completo y puede incluir imagen e " +
                            "información de salud, considerada sensible. Se usaría para " +
                            "registrar el caso y apoyar su evaluación; LUMA no reemplaza " +
                            "un diagnóstico médico.",
                    )
                    TextButton(onClick = { showPrivacyNotice = true }) {
                        Text("Leer finalidades, derechos y tratamiento")
                    }
                }
            }
            ConsentCheckbox(
                checked = consentAnalysis,
                onCheckedChange = { checked ->
                    consentAnalysis = checked
                    if (!checked) signature = null
                },
                label = "Autorizo el tratamiento de mis datos personales y de salud, " +
                    "incluido mi nombre completo, para registrar y evaluar este caso.",
            )
            if (consentAnalysis) {
                Text(
                    "Firma en pantalla",
                    style = MaterialTheme.typography.titleMedium,
                )
                SignaturePad(onSignatureSaved = { signature = it })
                if (signature != null) {
                    Text("Firma guardada en este formulario.")
                }
            } else {
                Text("Marca la casilla para habilitar la firma en pantalla.")
            }
            Button(
                onClick = { step = IntakeStep.DETAILS },
                enabled = consentAnalysis && signature != null,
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
            OutlinedTextField(
                value = healthFacility,
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Centro de salud público (E.S.E.)") },
                placeholder = { Text("Selecciona una sede") },
                trailingIcon = {
                    TextButton(
                        onClick = {
                            facilitySearch = ""
                            showFacilityPicker = true
                        },
                    ) {
                        Text("Elegir")
                    }
                },
                readOnly = true,
                maxLines = 3,
            )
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
                                consentResearch = false,
                                consentMethod = ConsentMethod.SIGNATURE,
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
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label)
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
                Text(
                    "Finalidad: registrar la información del caso y apoyar su evaluación " +
                        "y eventual revisión clínica. La app no emite un diagnóstico.",
                )
                Text(
                    "Datos: nombre completo, sede, zona corporal, evolución, edad aproximada, " +
                        "sexo y, cuando se capture, imagen de la lesión. La información de salud " +
                        "y la imagen pueden ser datos sensibles.",
                )
                Text(
                    "El nombre completo se guarda únicamente en el borrador local cifrado del " +
                        "dispositivo y se excluye de la cola de sincronización de casos.",
                )
                Text(
                    "La autorización para tratar datos sensibles debe ser libre, previa, " +
                        "expresa e informada. No estás obligado a autorizarla; si no lo haces, " +
                        "este caso no se registrará en LUMA.",
                )
                Text(
                    "Puedes solicitar conocer, actualizar o rectificar tus datos, pedir " +
                        "prueba de la autorización y, cuando corresponda, solicitar su " +
                        "revocatoria o supresión y presentar consultas o reclamos.",
                )
                Text(
                    "Responsable, canal para ejercer estos derechos, conservación y " +
                        "circulación de los datos: pendientes de definición y aprobación " +
                        "por la institución responsable.",
                )
                Text(
                    "Este aviso es un borrador funcional basado en la Ley 1581 de 2012. " +
                        "Debe ser revisado y aprobado por la institución y su responsable " +
                        "de protección de datos antes de usarlo con personas.",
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
