package co.edu.fup.innovatech.luma.ui.capture

import co.edu.fup.innovatech.luma.R
import androidx.compose.ui.res.stringResource
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderTitle
import co.edu.fup.innovatech.luma.ui.components.bleedHorizontal
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.edu.fup.innovatech.luma.data.local.EncryptedFileStore
import co.edu.fup.innovatech.luma.ui.result.CaseAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.concurrent.Executors

private val QualityGoodContainer = Color(0xFFE6F6EA)
private val QualityGoodContent = Color(0xFF1D5B33)
private val QualityGoodBorder = Color(0xFFB7E2C2)
private val QualityBadContainer = Color(0xFFFBE7E6)
private val QualityBadContent = Color(0xFF8C1D18)
private val QualityBadBorder = Color(0xFFF1C2BF)
private val GuideReady = Color(0xFF1FA463)

@Composable
fun CaptureScreen(
    intakeId: String,
    onAnalyze: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val encryptedFileStore = remember(context) { EncryptedFileStore(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var hasCameraPermission by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var quality by remember { mutableStateOf<CaptureQuality?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var captureError by remember { mutableStateOf<String?>(null) }
    // Textos que se usan fuera de la composición (callbacks de la cámara y corrutinas).
    val permissionNeeded = stringResource(R.string.capture_permission_needed)
    val readError = stringResource(R.string.capture_read_error)
    val saveError = stringResource(R.string.capture_save_error)
    val encryptError = stringResource(R.string.capture_encrypt_error)
    val storageError = stringResource(R.string.capture_storage_error)
    val takeError = stringResource(R.string.capture_take_error)
    val notReadyError = stringResource(R.string.capture_not_ready)
    val noAccessError = stringResource(R.string.capture_no_access)
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) captureError = permissionNeeded
    }
    val controller = remember(context) {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS)
            imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
            // Enfoque al tocar y zoom los maneja la pantalla (con indicador y sin conflictos).
            isTapToFocusEnabled = false
            isPinchToZoomEnabled = false
        }
    }
    var zoomRatio by remember { mutableStateOf(1f) }

    /** Zoom con dos dedos, dentro de los límites que permite la cámara. */
    fun zoomBy(factor: Float) {
        val zoomState = controller.zoomState.value ?: return
        val target = (zoomRatio * factor).coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
        zoomRatio = target
        controller.setZoomRatio(target)
    }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var focusIndicator by remember { mutableStateOf<FocusIndicator?>(null) }
    val focusTracker = remember { FocusTracker() }
    var lastFocusRequestMillis by remember { mutableStateOf(0L) }

    /**
     * Enfoca y ajusta la exposición en [point] (coordenadas de la vista previa, en px). El área
     * es amplia porque la piel lisa tiene poco contraste, y el enfoque queda fijo en ese punto
     * hasta el siguiente toque (no vuelve a buscar solo mientras se sostiene el teléfono).
     */
    fun focusAt(point: Offset) {
        val view = previewView ?: return
        val cameraControl = controller.cameraControl ?: return
        val meteringPoint = view.meteringPointFactory.createPoint(point.x, point.y, METERING_AREA)
        val action = FocusMeteringAction.Builder(
            meteringPoint,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
        )
            .disableAutoCancel()
            .build()
        val indicator = FocusIndicator(point, FocusState.FOCUSING)
        focusIndicator = indicator
        lastFocusRequestMillis = SystemClock.elapsedRealtime()
        val future = cameraControl.startFocusAndMetering(action)
        future.addListener(
            {
                val focused = runCatching { future.get().isFocusSuccessful }.getOrDefault(false)
                focusTracker.onCameraFocusResult(focused, SystemClock.elapsedRealtime())
                if (focusIndicator === indicator) {
                    focusIndicator = indicator.copy(
                        state = if (focused) FocusState.FOCUSED else FocusState.FAILED,
                    )
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    // Oculta el indicador un momento después de terminar de enfocar.
    LaunchedEffect(focusIndicator) {
        val current = focusIndicator ?: return@LaunchedEffect
        if (current.state != FocusState.FOCUSING) {
            delay(FOCUS_INDICATOR_MILLIS)
            if (focusIndicator == current) focusIndicator = null
        }
    }

    DisposableEffect(controller, lifecycleOwner, hasCameraPermission, analysisExecutor) {
        if (hasCameraPermission) {
            controller.bindToLifecycle(lifecycleOwner)
            // Primer enfoque en el centro, donde va la lesión, apenas la cámara está lista.
            controller.initializationFuture.addListener(
                {
                    previewView?.let { view ->
                        if (view.width > 0 && view.height > 0) {
                            focusAt(Offset(view.width / 2f, view.height / 2f))
                        }
                    }
                },
                ContextCompat.getMainExecutor(context),
            )
            controller.setImageAnalysisAnalyzer(analysisExecutor) { image ->
                val measured = try {
                    CaptureQualityAnalyzer.analyze(image)
                } finally {
                    image.close()
                }
                val inFocus = focusTracker.isInFocus(measured.sharpness, SystemClock.elapsedRealtime())
                val measuredQuality = measured.copy(isInFocus = inFocus)
                mainHandler.post { quality = measuredQuality }
            }
        }
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
        }
    }
    // Ayuda automática: si la imagen lleva un rato borrosa y nadie ha tocado la pantalla,
    // vuelve a enfocar el centro, donde va la lesión.
    LaunchedEffect(hasCameraPermission) {
        if (!hasCameraPermission) return@LaunchedEffect
        var blurrySinceMillis = 0L
        while (true) {
            delay(AUTO_FOCUS_CHECK_MILLIS)
            val now = SystemClock.elapsedRealtime()
            val current = quality
            if (current == null || current.isInFocus || isCapturing) {
                blurrySinceMillis = 0L
                continue
            }
            if (blurrySinceMillis == 0L) blurrySinceMillis = now
            if (
                now - blurrySinceMillis >= AUTO_FOCUS_AFTER_BLURRY_MILLIS &&
                now - lastFocusRequestMillis >= AUTO_FOCUS_MIN_GAP_MILLIS
            ) {
                previewView?.let { view ->
                    if (view.width > 0 && view.height > 0) {
                        focusAt(Offset(view.width / 2f, view.height / 2f))
                    }
                }
                blurrySinceMillis = 0L
            }
        }
    }

    DisposableEffect(analysisExecutor) {
        onDispose { analysisExecutor.shutdown() }
    }

    fun saveCapturedImage(image: ImageProxy) {
        val jpegBytes = try {
            image.toJpegBytes()
        } catch (error: IOException) {
            image.close()
            scope.launch {
                captureError = error.localizedMessage ?: readError
                isCapturing = false
            }
            return
        }
        image.close()
        scope.launch {
            captureError = null
            try {
                withContext(Dispatchers.IO) {
                    encryptedFileStore.encrypt(CaseAnalyzer.imageName(intakeId), jpegBytes)
                }
                onAnalyze()
            } catch (error: IOException) {
                captureError = error.localizedMessage ?: saveError
            } catch (error: GeneralSecurityException) {
                captureError = encryptError
            } catch (error: SecurityException) {
                captureError = storageError
            } finally {
                isCapturing = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LumaHeaderTitle(
            title = stringResource(R.string.capture_title),
            modifier = Modifier.bleedHorizontal(16.dp),
            extendBelow = 0.dp,
        )
        Text(stringResource(R.string.capture_instructions))
        Text(
            stringResource(R.string.capture_skin_only),
            style = MaterialTheme.typography.bodySmall,
        )

        if (hasCameraPermission) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .clip(RoundedCornerShape(20.dp)),
            ) {
                AndroidView(
                    factory = { viewContext ->
                        PreviewView(viewContext).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            this.controller = controller
                            previewView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                FramingGuide(ready = captureBlocker(quality) == null, modifier = Modifier.fillMaxSize())
                focusIndicator?.let { FocusRing(it, Modifier.fillMaxSize()) }
                if (zoomRatio > 1.05f) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.55f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    ) {
                        Text(
                            "%.1fx".format(zoomRatio),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                // Capa transparente encima de todo: PreviewView se queda con los toques que
                // recibe, así que los gestos se atienden aquí antes de que lleguen a ella.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(controller) {
                            detectTapGestures(onTap = { offset -> focusAt(offset) })
                        }
                        .pointerInput(controller) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    if (event.changes.count { it.pressed } >= 2) {
                                        val zoomChange = event.calculateZoom()
                                        if (zoomChange != 1f) {
                                            zoomBy(zoomChange)
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                )
            }
            Text(
                stringResource(R.string.capture_focus_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CaptureQualityStatus(quality)
        } else {
            Text(stringResource(R.string.capture_allow_access))
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text(stringResource(R.string.capture_allow_camera))
            }
        }

        captureError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val blocker = if (hasCameraPermission) captureBlocker(quality) else null
        if (blocker != null && !isCapturing) {
            Text(
                stringResource(blocker),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(
            onClick = {
                isCapturing = true
                captureError = null
                try {
                    controller.takePicture(
                        analysisExecutor,
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                saveCapturedImage(image)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                scope.launch {
                                    captureError = exception.localizedMessage ?: takeError
                                    isCapturing = false
                                }
                            }
                        },
                    )
                } catch (error: IllegalStateException) {
                    captureError = error.localizedMessage ?: notReadyError
                    isCapturing = false
                } catch (error: SecurityException) {
                    captureError = noAccessError
                    isCapturing = false
                }
            },
            enabled = hasCameraPermission && !isCapturing && blocker == null,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            if (isCapturing) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
            } else {
                Icon(Icons.Outlined.PhotoCamera, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.capture_take_photo), style = MaterialTheme.typography.titleMedium)
            }
        }
        OutlinedButton(
            onClick = onBack,
            enabled = !isCapturing,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(stringResource(R.string.capture_back))
        }
    }
}

@Composable
private fun CaptureQualityStatus(quality: CaptureQuality?) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        QualityChip(
            icon = Icons.Outlined.LightMode,
            label = when {
                quality == null -> stringResource(R.string.capture_light_checking)
                quality.isWellLit -> stringResource(R.string.capture_light_ok)
                else -> stringResource(R.string.capture_light_bad)
            },
            ok = quality?.isWellLit,
            modifier = Modifier.weight(1f),
        )
        QualityChip(
            icon = Icons.Outlined.CenterFocusStrong,
            label = when {
                quality == null -> stringResource(R.string.capture_focus_checking)
                quality.isInFocus -> stringResource(R.string.capture_focus_ok)
                else -> stringResource(R.string.capture_focus_bad)
            },
            ok = quality?.isInFocus,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Estado de una condición de calidad: verde si se cumple, rojo si no, gris mientras se evalúa. */
@Composable
private fun QualityChip(icon: ImageVector, label: String, ok: Boolean?, modifier: Modifier = Modifier) {
    val (container, content, border) = when (ok) {
        true -> Triple(QualityGoodContainer, QualityGoodContent, QualityGoodBorder)
        false -> Triple(QualityBadContainer, QualityBadContent, QualityBadBorder)
        null -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Color.Transparent)
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content,
        border = BorderStroke(1.dp, border),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private const val METERING_AREA = 0.25f
private const val AUTO_FOCUS_CHECK_MILLIS = 500L
private const val AUTO_FOCUS_AFTER_BLURRY_MILLIS = 2_000L
private const val AUTO_FOCUS_MIN_GAP_MILLIS = 4_000L
private const val FOCUS_INDICATOR_MILLIS = 900L
private val FocusFailed = Color(0xFFFFC857)

internal enum class FocusState { FOCUSING, FOCUSED, FAILED }

internal data class FocusIndicator(val point: Offset, val state: FocusState)

/** Círculo donde se tocó: blanco mientras enfoca, verde si enfocó, ámbar si no pudo. */
@Composable
private fun FocusRing(indicator: FocusIndicator, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val color = when (indicator.state) {
            FocusState.FOCUSING -> Color.White
            FocusState.FOCUSED -> GuideReady
            FocusState.FAILED -> FocusFailed
        }
        val radius = if (indicator.state == FocusState.FOCUSING) 40.dp.toPx() else 32.dp.toPx()
        drawCircle(
            color = color,
            radius = radius,
            center = indicator.point,
            style = Stroke(width = 3.dp.toPx()),
        )
        drawCircle(color = color, radius = 3.dp.toPx(), center = indicator.point)
    }
}

/** Esquinas de encuadre sobre la cámara: verdes cuando la foto se puede tomar. */
@Composable
private fun FramingGuide(ready: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val color = if (ready) GuideReady else Color.White
        val side = size.minDimension * 0.55f
        val left = (size.width - side) / 2
        val top = (size.height - side) / 2
        val arm = side * 0.16f
        val stroke = 5.dp.toPx()
        listOf(
            Triple(Offset(left, top), 1f, 1f),
            Triple(Offset(left + side, top), -1f, 1f),
            Triple(Offset(left, top + side), 1f, -1f),
            Triple(Offset(left + side, top + side), -1f, -1f),
        ).forEach { (corner, dx, dy) ->
            drawLine(color, corner, corner + Offset(arm * dx, 0f), strokeWidth = stroke, cap = StrokeCap.Square)
            drawLine(color, corner, corner + Offset(0f, arm * dy), strokeWidth = stroke, cap = StrokeCap.Square)
        }
    }
}

private fun ImageProxy.toJpegBytes(): ByteArray {
    if (format != ImageFormat.JPEG) {
        throw IOException("La cámara no entregó la fotografía en formato JPEG.")
    }
    val plane = planes.singleOrNull()
        ?: throw IOException("La cámara entregó una fotografía inválida.")
    val buffer = plane.buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    if (bytes.size < 3 ||
        bytes[0] != 0xff.toByte() ||
        bytes[1] != 0xd8.toByte() ||
        bytes[2] != 0xff.toByte()
    ) {
        throw IOException("La fotografía JPEG está dañada.")
    }
    return bytes
}
