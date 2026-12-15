package co.edu.fup.innovatech.luma.sync

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import co.edu.fup.innovatech.luma.data.local.EncryptedFileStore
import co.edu.fup.innovatech.luma.data.local.RoomCaseQueue
import co.edu.fup.innovatech.luma.data.remote.CaseUploader
import co.edu.fup.innovatech.luma.data.remote.NoActiveSessionException
import co.edu.fup.innovatech.luma.data.remote.StoredSessionTokens
import co.edu.fup.innovatech.luma.data.remote.UploadOutcome
import co.edu.fup.innovatech.luma.domain.model.ConsentMethod
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.concurrent.TimeUnit

/**
 * Sincronización diferida (Sprint 5): envía a la API los casos pendientes de la cuenta con sesión
 * activa. Corre solo con conexión; si falla la red, WorkManager reintenta con espera creciente.
 * La API reconoce el id del caso, así que un reintento no crea duplicados.
 */
class CaseSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uploader = CaseUploader.create() ?: return Result.success()
        val token = try {
            StoredSessionTokens(applicationContext).fresh()
        } catch (error: NoActiveSessionException) {
            // Sin sesión vigente: se vuelve a programar cuando el usuario inicie sesión.
            return Result.success()
        } catch (error: IOException) {
            return Result.retry()
        }

        val queue = RoomCaseQueue(applicationContext)
        val files = EncryptedFileStore(applicationContext)
        val pending = try {
            queue.pendingFor(token.userId)
        } catch (error: SQLiteException) {
            return Result.retry()
        }

        for (case in pending) {
            val image: ByteArray
            val signature: ByteArray?
            try {
                image = files.decrypt(case.imagePath)
                signature = if (case.intake.consentMethod == ConsentMethod.SIGNATURE) {
                    files.decrypt(requireNotNull(case.intake.signatureEvidencePath))
                } else {
                    null
                }
            } catch (error: IOException) {
                queue.recordSyncError(case.id, "No se pudo leer la foto o la firma cifrada")
                continue
            } catch (error: GeneralSecurityException) {
                queue.recordSyncError(case.id, "No se pudo descifrar la foto o la firma")
                continue
            } catch (error: SecurityException) {
                queue.recordSyncError(case.id, "La foto o la firma no están en el almacenamiento cifrado")
                continue
            }

            when (val outcome = uploader.upload(token.accessToken, case, image, signature)) {
                UploadOutcome.Accepted -> {
                    queue.markSynced(case.id)
                    // La copia local ya no es necesaria: el servidor la guarda cifrada.
                    runCatching { files.delete(case.imagePath) }
                    case.intake.signatureEvidencePath?.let { path -> runCatching { files.delete(path) } }
                }
                is UploadOutcome.Rejected -> queue.recordSyncError(case.id, outcome.reason)
                UploadOutcome.Unauthorized -> return Result.success()
                is UploadOutcome.Retry -> return Result.retry()
            }
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK = "luma-case-sync"

        /** Programa un envío; si ya hay uno en curso, se encadena para incluir casos nuevos. */
        fun schedule(context: Context) {
            val request = OneTimeWorkRequestBuilder<CaseSyncWorker>()
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
