package co.edu.fup.innovatech.luma.ui.result

import android.content.Context
import android.database.sqlite.SQLiteException
import android.os.SystemClock
import co.edu.fup.innovatech.luma.data.local.EncryptedFileStore
import co.edu.fup.innovatech.luma.data.local.RoomCaseQueue
import co.edu.fup.innovatech.luma.domain.model.SkinCase
import co.edu.fup.innovatech.luma.ml.InvalidModelCardException
import co.edu.fup.innovatech.luma.ml.MindSporeSkinClassifier
import co.edu.fup.innovatech.luma.ml.ModelNotApprovedException
import co.edu.fup.innovatech.luma.ml.jpegToModelInput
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

    data class Failed(val message: String) : AnalysisState
}

/**
 * F1.5: analiza en el teléfono la foto cifrada de un ingreso y guarda el caso en la cola local
 * (pendiente de envío). No necesita internet.
 */
class CaseAnalyzer(context: Context) {
    private val appContext = context.applicationContext
    private val caseStore = RoomCaseQueue(appContext)
    private val fileStore = EncryptedFileStore(appContext)

    suspend fun analyze(intakeId: String): AnalysisState = try {
        val intake = caseStore.find(intakeId)
            ?: return AnalysisState.Failed("No se encontraron los datos de este ingreso.")
        val imagePath = fileStore.pathFor(imageName(intakeId))
        val jpeg = withContext(Dispatchers.IO) { fileStore.decrypt(imagePath) }

        val (classification, modelVersion, elapsed) = withContext(Dispatchers.Default) {
            MindSporeSkinClassifier.load(appContext).use { classifier ->
                val started = SystemClock.elapsedRealtime()
                val pixels = jpegToModelInput(jpeg, classifier.card.inputSize)
                val result = classifier.classify(pixels)
                Triple(result, classifier.card.modelVersion, SystemClock.elapsedRealtime() - started)
            }
        }

        val case = SkinCase(
            id = intakeId,
            imagePath = imagePath,
            intake = intake,
            classification = classification,
            modelVersion = modelVersion,
            createdAt = System.currentTimeMillis(),
        )
        caseStore.enqueue(case)
        AnalysisState.Completed(case, classification.toResultVariant(), elapsed)
    } catch (error: ModelNotApprovedException) {
        AnalysisState.Failed(
            "El modelo instalado (${error.card.modelVersion}) no está aprobado por la Compuerta " +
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

    companion object {
        /** Nombre con que [co.edu.fup.innovatech.luma.ui.capture.CaptureScreen] cifra la foto. */
        fun imageName(intakeId: String) = "lesion_$intakeId"
    }
}
