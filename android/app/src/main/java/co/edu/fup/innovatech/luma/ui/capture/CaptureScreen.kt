package co.edu.fup.innovatech.luma.ui.capture

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.concurrent.Executors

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
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) captureError = "Se necesita permiso de cámara para tomar la foto."
    }
    val controller = remember(context) {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS)
            imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
        }
    }

    DisposableEffect(controller, lifecycleOwner, hasCameraPermission, analysisExecutor) {
        if (hasCameraPermission) {
            controller.bindToLifecycle(lifecycleOwner)
            controller.setImageAnalysisAnalyzer(analysisExecutor) { image ->
                val measuredQuality = try {
                    CaptureQualityAnalyzer.analyze(image)
                } finally {
                    image.close()
                }
                mainHandler.post { quality = measuredQuality }
            }
        }
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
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
                captureError = error.localizedMessage ?: "No se pudo leer la fotografía."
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
                captureError = error.localizedMessage ?: "No se pudo guardar la foto cifrada."
            } catch (error: GeneralSecurityException) {
                captureError = "No se pudo cifrar la fotografía de forma segura."
            } catch (error: SecurityException) {
                captureError = "El almacenamiento cifrado no está disponible."
            } finally {
                isCapturing = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Captura guiada (F1.4)", style = MaterialTheme.typography.headlineSmall)
        Text("Centra la lesión, evita reflejos y mantén el teléfono quieto.")
        Text(
            "Fotografía solo la lesión sobre la piel; no fotografíes pantallas, papeles ni objetos.",
            style = MaterialTheme.typography.bodySmall,
        )

        if (hasCameraPermission) {
            AndroidView(
                factory = { viewContext ->
                    PreviewView(viewContext).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        this.controller = controller
                    }
                },
                modifier = Modifier.fillMaxWidth().height(360.dp),
            )
            CaptureQualityStatus(quality)
        } else {
            Text("Permite el acceso a la cámara para continuar.")
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Permitir cámara")
            }
        }

        captureError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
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
                                    captureError = exception.localizedMessage
                                        ?: "No se pudo tomar la fotografía."
                                    isCapturing = false
                                }
                            }
                        },
                    )
                } catch (error: IllegalStateException) {
                    captureError = error.localizedMessage ?: "La cámara no está lista."
                    isCapturing = false
                } catch (error: SecurityException) {
                    captureError = "No se pudo acceder a la cámara."
                    isCapturing = false
                }
            },
            enabled = hasCameraPermission && !isCapturing && quality != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (isCapturing) {
                CircularProgressIndicator()
            } else {
                Text("Tomar fotografía")
            }
        }
        OutlinedButton(
            onClick = onBack,
            enabled = !isCapturing,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Volver")
        }
    }
}

@Composable
private fun CaptureQualityStatus(quality: CaptureQuality?) {
    if (quality == null) {
        Text("Evaluando luz y enfoque…")
        return
    }
    Text(
        "Iluminación: " + if (quality.isWellLit) "adecuada" else "ajusta la luz",
        color = if (quality.isWellLit) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.error,
    )
    Text(
        "Enfoque: " + if (quality.isInFocus) "nítido" else "mantén la lesión estable y espera",
        color = if (quality.isInFocus) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.error,
    )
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
