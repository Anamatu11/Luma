package co.edu.fup.innovatech.luma.ui.result

import androidx.annotation.StringRes
import co.edu.fup.innovatech.luma.R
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

    /**
     * @property message texto del error; [formatArg] lo completa si el texto lo necesita.
     * @property rawMessage mensaje del sistema, que se muestra tal cual si existe.
     */
    data class Failed(
        @StringRes val message: Int,
        val formatArg: String? = null,
        val rawMessage: String? = null,
    ) : AnalysisState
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
            ?: return AnalysisState.Failed(R.string.analysis_intake_missing)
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
        AnalysisState.Failed(R.string.analysis_model_not_approved, formatArg = error.modelVersion)
    } catch (error: InvalidModelCardException) {
        AnalysisState.Failed(R.string.analysis_invalid_card, formatArg = error.message.orEmpty())
    } catch (error: GeneralSecurityException) {
        AnalysisState.Failed(R.string.analysis_decrypt_error)
    } catch (error: SecurityException) {
        AnalysisState.Failed(R.string.capture_storage_error)
    } catch (error: IOException) {
        AnalysisState.Failed(R.string.analysis_failed, rawMessage = error.localizedMessage)
    } catch (error: SQLiteException) {
        AnalysisState.Failed(R.string.analysis_local_storage_error)
    } catch (error: IllegalArgumentException) {
        AnalysisState.Failed(R.string.analysis_invalid_result, rawMessage = error.localizedMessage)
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
