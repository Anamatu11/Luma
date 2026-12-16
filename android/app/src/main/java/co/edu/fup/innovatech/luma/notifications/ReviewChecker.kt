package co.edu.fup.innovatech.luma.notifications

import android.content.Context
import co.edu.fup.innovatech.luma.data.local.RoomCaseQueue
import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.data.remote.LumaCasesRepository
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

/** Cada cuánto se consultan revisiones nuevas mientras la app está abierta. */
internal const val REVIEW_CHECK_INTERVAL_MILLIS = 60_000L

/**
 * Consulta los casos del promotor y avisa los que el dermatólogo revisó desde la última vez.
 * Solo corre con la app abierta y la sesión activa: respeta el cierre de sesión por inactividad.
 * Sin conexión o con error del servidor no hace nada; se reintenta en la siguiente consulta.
 */
internal suspend fun checkForNewReviews(
    context: Context,
    userId: String,
    casesRepository: LumaCasesRepository,
    accessTokenProvider: AccessTokenProvider,
    store: ReviewNotificationStore = ReviewNotificationStore(context),
    notifier: ReviewNotifier = ReviewNotifier(context),
) {
    val cases = try {
        casesRepository.myCases(accessTokenProvider.freshAccessToken())
    } catch (error: CancellationException) {
        throw error
    } catch (error: HttpException) {
        return
    } catch (error: IOException) {
        return
    }
    val diff = diffReviewedCases(cases, store.seenReviewedIds(userId))
    store.record(userId, diff)
    if (diff.newlyReviewed.isEmpty()) return
    val names = try {
        RoomCaseQueue(context).patientNames(diff.newlyReviewed.map { it.id })
    } catch (error: CancellationException) {
        throw error
    } catch (error: RuntimeException) {
        emptyMap()
    }
    notifier.notifyReviewed(diff.newlyReviewed, names)
}
