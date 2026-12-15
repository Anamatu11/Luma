package co.edu.fup.innovatech.luma.ml

import android.content.Context
import co.edu.fup.innovatech.luma.domain.model.Classification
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

/**
 * Inferencia local con MindSpore Lite sobre `assets/luma.ms`, usando los umbrales de
 * `assets/model_card.json`. Funciona sin internet. Cerrar con [close] al terminar.
 */
class MindSporeSkinClassifier private constructor(
    override val card: ModelCard,
    private val context: MSContext,
    private val model: Model,
) : SkinClassifier, Closeable {
    private var closed = false

    @Synchronized
    override fun classify(pixels: FloatArray): Classification {
        check(!closed) { "El clasificador ya fue cerrado" }
        val expectedValues = card.inputSize * card.inputSize * 3
        require(pixels.size == expectedValues) {
            "La imagen debe tener $expectedValues valores; tiene ${pixels.size}"
        }
        val input = model.inputs.singleOrNull()
            ?: throw IOException("El modelo debe tener una sola entrada")
        if (!input.setData(pixels)) throw IOException("No se pudo cargar la imagen en el modelo")
        if (!model.predict()) throw IOException("El modelo no pudo analizar la imagen")
        val output = model.outputs.singleOrNull()?.floatData
            ?: throw IOException("El modelo no devolvió resultados")
        return decideScreening(output, card)
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        model.free()
        context.free()
    }

    companion object {
        const val MODEL_ASSET = "luma.ms"
        const val CARD_ASSET = "model_card.json"
        private const val THREADS = 2

        /**
         * Carga el modelo empaquetado.
         * @throws InvalidModelCardException si la tarjeta no cumple el contrato.
         * @throws ModelNotApprovedException si la Compuerta no aprobó el modelo.
         * @throws IOException si el modelo no se puede cargar en este dispositivo.
         */
        fun load(appContext: Context): MindSporeSkinClassifier {
            val card = appContext.assets.open(CARD_ASSET).bufferedReader(Charsets.UTF_8).use {
                ModelCard.parse(it.readText())
            }
            if (!card.isApproved) throw ModelNotApprovedException(card)

            val buffer = mapAsset(appContext, MODEL_ASSET)
            return try {
                build(card, buffer)
            } catch (error: LinkageError) {
                // Librerías nativas ausentes (p. ej., emulador x86): solo se incluyen ARM.
                throw IOException("MindSpore Lite no está disponible en este dispositivo", error)
            }
        }

        private fun build(card: ModelCard, buffer: MappedByteBuffer): MindSporeSkinClassifier {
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
                throw IOException("No se pudo cargar el modelo ${card.modelVersion}")
            }
            val inputShape = model.inputs.singleOrNull()?.shape?.toList()
            val expectedShape = listOf(1, card.inputSize, card.inputSize, 3)
            if (inputShape != expectedShape) {
                model.free()
                msContext.free()
                throw IOException("La entrada del modelo ($inputShape) no coincide con la tarjeta")
            }
            return MindSporeSkinClassifier(card, msContext, model)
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

class ModelNotApprovedException(val card: ModelCard) :
    IllegalStateException("El modelo ${card.modelVersion} no está aprobado por la Compuerta (${card.gateStatus})")
