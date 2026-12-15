package co.edu.fup.innovatech.luma.ml

import android.content.Context
import android.content.pm.ApplicationInfo
import com.mindspore.Model
import com.mindspore.config.CpuBindMode
import com.mindspore.config.DeviceType
import com.mindspore.config.MSContext
import com.mindspore.config.ModelType
import java.io.Closeable
import java.io.FileInputStream
import java.io.IOException
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/** Ejecuta un modelo `.ms` empaquetado en assets con MindSpore Lite, sin internet. */
internal class MindSporeRunner private constructor(
    private val context: MSContext,
    private val model: Model,
    private val inputSize: Int,
) : Closeable {
    private var closed = false

    /** @param pixels imagen [inputSize] x [inputSize] en NHWC, RGB 0..1 */
    @Synchronized
    fun run(pixels: FloatArray): FloatArray {
        check(!closed) { "El modelo ya fue cerrado" }
        val expectedValues = inputSize * inputSize * 3
        require(pixels.size == expectedValues) {
            "La imagen debe tener $expectedValues valores; tiene ${pixels.size}"
        }
        val input = model.inputs.singleOrNull()
            ?: throw IOException("El modelo debe tener una sola entrada")
        if (!input.setData(pixels)) throw IOException("No se pudo cargar la imagen en el modelo")
        if (!model.predict()) throw IOException("El modelo no pudo analizar la imagen")
        return model.outputs.singleOrNull()?.floatData
            ?: throw IOException("El modelo no devolvió resultados")
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        model.free()
        context.free()
    }

    companion object {
        private const val THREADS = 2

        /** @throws IOException si el modelo no se puede cargar en este dispositivo. */
        fun open(appContext: Context, assetName: String, inputSize: Int): MindSporeRunner {
            if (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                // MindSpore Lite 2.9.0 lee un campo boolean con GetIntField; la verificación JNI
                // de las compilaciones depurables cierra la app. Se evita en lugar de fallar.
                throw IOException(
                    "El análisis no está disponible en la compilación debug. Instala la variante " +
                        "qa para probar el modelo en el celular.",
                )
            }
            val buffer = mapAsset(appContext, assetName)
            return try {
                build(buffer, assetName, inputSize)
            } catch (error: LinkageError) {
                // Librerías nativas ausentes (p. ej., emulador x86): solo se incluyen ARM.
                throw IOException("MindSpore Lite no está disponible en este dispositivo", error)
            }
        }

        private fun build(buffer: MappedByteBuffer, assetName: String, inputSize: Int): MindSporeRunner {
            val msContext = MSContext().apply {
                if (!init(THREADS, CpuBindMode.HIGHER_CPU)) {
                    throw IOException("No se pudo iniciar MindSpore Lite")
                }
                if (!addDeviceInfo(DeviceType.DT_CPU, false, 0)) {
                    free()
                    throw IOException("No se pudo configurar la CPU para MindSpore Lite")
                }
            }
            val model = Model()
            if (!model.build(buffer, ModelType.MT_MINDIR, msContext)) {
                model.free()
                msContext.free()
                throw IOException("No se pudo cargar el modelo $assetName")
            }
            val inputShape = model.inputs.singleOrNull()?.shape?.toList()
            if (inputShape != listOf(1, inputSize, inputSize, 3)) {
                model.free()
                msContext.free()
                throw IOException("La entrada de $assetName ($inputShape) no coincide con su tarjeta")
            }
            return MindSporeRunner(msContext, model, inputSize)
        }

        private fun mapAsset(appContext: Context, name: String): MappedByteBuffer =
            appContext.assets.openFd(name).use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { stream ->
                    stream.channel.map(
                        FileChannel.MapMode.READ_ONLY,
                        descriptor.startOffset,
                        descriptor.declaredLength,
                    )
                }
            }
    }
}

internal fun readAssetText(appContext: Context, name: String): String =
    appContext.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }
