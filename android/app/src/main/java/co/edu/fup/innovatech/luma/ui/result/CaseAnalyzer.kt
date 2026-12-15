package co.edu.fup.innovatech.luma.ui.result

import android.content.Context
import android.database.sqlite.SQLiteException
import android.os.SystemClock
import co.edu.fup.innovatech.luma.data.local.EncryptedFileStore
import co.edu.fup.innovatech.luma.data.local.RoomCaseQueue
import co.edu.fup.innovatech.luma.domain.model.Classification
import co.edu.fup.innovatech.luma.domain.model.SkinCase
import co.edu.fup.innovatech.luma.ml.InvalidModelCardException
import co.edu.fup.innovatech.luma.ml.MindSporeSkinClassifier
import co.edu.fup.innovatech.luma.ml.MindSporeSkinDetector
import co.edu.fup.innovatech.luma.ml.ModelNotApprovedException
import co.edu.fup.innovatech.luma.ml.jpegToModelInput
import co.edu.fup.innovatech.luma.sync.CaseSyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException

sealed interface AnalysisState {
    data object Analyzing : AnalysisState

    /**
     * @property analysisMillis tiempo de preprocesamiento e inferencia en el teléfono.
     */
    data class Completed(
        val case: SkinCase,
        val variant: ResultVariant,
        val analysisMillis: Long,
    ) : AnalysisState

    /** El detector no reconoció la foto como piel: no se clasifica ni se guarda el caso. */
    data object NotSkin : AnalysisState

    data class Failed(val message: String) : AnalysisState
}

/**
 * F1.5: analiza en el teléfono la foto cifrada de un ingreso. Primero confirma con el detector
 * que la foto sea de piel; después la clasifica y guarda el caso en la cola local (pendiente de
 * envío). No necesita internet.
 */
class CaseAnalyzer(context: Context) {
    private val appContext = context.applicationContext
    private val caseStore = RoomCaseQueue(appContext)
    private val fileStore = EncryptedFileStore(appContext)

    suspend fun analyze(intakeId: String, ownerUserId: String): AnalysisState = try {
        val intake = caseStore.find(intakeId)
            ?: return AnalysisState.Failed("No se encontraron los datos de este ingreso.")
        val imagePath = fileStore.pathFor(imageName(intakeId))
        val jpeg = withContext(Dispatchers.IO) { fileStore.decrypt(imagePath) }

        when (val outcome = withContext(Dispatchers.Default) { runModels(jpeg) }) {
            ModelOutcome.NotSkin -> AnalysisState.NotSkin
            is ModelOutcome.Classified -> {
                val case = SkinCase(
                    id = intakeId,
                    imagePath = imagePath,
                    intake = intake,
                    classification = outcome.classification,
                    modelVersion = outcome.modelVersion,
                    createdAt = System.currentTimeMillis(),
                )
                caseStore.enqueue(case, ownerUserId)
                CaseSyncWorker.schedule(appContext)
                AnalysisState.Completed(case, outcome.classification.toResultVariant(), outcome.millis)
            }
        }
    } catch (error: ModelNotApprovedException) {
        AnalysisState.Failed(
            "El modelo instalado (${error.modelVersion}) no está aprobado por la Compuerta " +
                "de equidad; no se muestran resultados.",
        )
    } catch (error: InvalidModelCardException) {
        AnalysisState.Failed("La tarjeta del modelo no es válida: ${error.message}")
    } catch (error: GeneralSecurityException) {
        AnalysisState.Failed("No se pudo descifrar la fotografía de forma segura.")
    } catch (error: SecurityException) {
        AnalysisState.Failed("El almacenamiento cifrado no está disponible.")
    } catch (error: IOException) {
        AnalysisState.Failed(error.localizedMessage ?: "No se pudo analizar la fotografía.")
    } catch (error: SQLiteException) {
        AnalysisState.Failed("No se pudo leer o guardar el caso en el almacenamiento local.")
    } catch (error: IllegalArgumentException) {
        AnalysisState.Failed(error.localizedMessage ?: "El resultado del modelo no es válido.")
    }

    /** Borra la foto rechazada por el detector para poder tomar otra en el mismo ingreso. */
    suspend fun discardPhoto(intakeId: String) {
        withContext(Dispatchers.IO) { fileStore.delete(fileStore.pathFor(imageName(intakeId))) }
    }

    private fun runModels(jpeg: ByteArray): ModelOutcome {
        val started = SystemClock.elapsedRealtime()
        val isSkin = MindSporeSkinDetector.load(appContext).use { detector ->
            detector.check(jpegToModelInput(jpeg, detector.card.inputSize)).isSkin
        }
        if (!isSkin) return ModelOutcome.NotSkin
        return MindSporeSkinClassifier.load(appContext).use { classifier ->
            val classification = classifier.classify(jpegToModelInput(jpeg, classifier.card.inputSize))
            ModelOutcome.Classified(
                classification = classification,
                modelVersion = classifier.card.modelVersion,
                millis = SystemClock.elapsedRealtime() - started,
            )
        }
    }

    private sealed interface ModelOutcome {
        data object NotSkin : ModelOutcome

        data class Classified(
            val classification: Classification,
            val modelVersion: String,
            val millis: Long,
        ) : ModelOutcome
    }

    companion object {
        /** Nombre con que [co.edu.fup.innovatech.luma.ui.capture.CaptureScreen] cifra la foto. */
        fun imageName(intakeId: String) = "lesion_$intakeId"
    }
}
