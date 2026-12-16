package co.edu.fup.innovatech.luma.notifications

import android.content.Context
import android.content.SharedPreferences
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseStatus
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseSummary
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Revisiones que aún no se habían avisado, y el estado que queda guardado tras avisarlas. */
internal data class ReviewDiff(
    val newlyReviewed: List<PromoterCaseSummary>,
    val seenReviewedIds: Set<String>,
)

/**
 * Casos revisados desde la última consulta. La primera vez (sin estado guardado) solo toma
 * nota de lo ya revisado y no avisa, para no inundar al promotor con revisiones antiguas.
 */
internal fun diffReviewedCases(
    cases: List<PromoterCaseSummary>,
    seenReviewedIds: Set<String>?,
): ReviewDiff {
    val reviewed = cases.filter { it.status == PromoterCaseStatus.REVIEWED }
    val allReviewedIds = reviewed.mapTo(mutableSetOf()) { it.id }
    if (seenReviewedIds == null) return ReviewDiff(emptyList(), allReviewedIds)
    return ReviewDiff(
        newlyReviewed = reviewed.filter { it.id !in seenReviewedIds },
        seenReviewedIds = seenReviewedIds + allReviewedIds,
    )
}

/**
 * Qué revisiones ya se avisaron y cuáles no ha visto el promotor, por cuenta. Guarda solo ids
 * de caso (seudónimos), nunca nombres ni datos clínicos.
 */
internal class ReviewNotificationStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun seenReviewedIds(userId: String): Set<String>? =
        prefs.getStringSet(seenKey(userId), null)?.toSet()

    fun unreadIds(userId: String): Set<String> =
        prefs.getStringSet(unreadKey(userId), emptySet())?.toSet().orEmpty()

    fun record(userId: String, diff: ReviewDiff) {
        val unread = unreadIds(userId) + diff.newlyReviewed.map { it.id }
        prefs.edit()
            .putStringSet(seenKey(userId), diff.seenReviewedIds)
            .putStringSet(unreadKey(userId), unread)
            .apply()
    }

    /** El promotor abrió Mis casos: las revisiones nuevas ya se vieron. */
    fun markAllRead(userId: String) {
        prefs.edit().remove(unreadKey(userId)).apply()
    }

    fun observeUnreadCount(userId: String): Flow<Int> = callbackFlow {
        val key = unreadKey(userId)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if (changed == null || changed == key) trySend(unreadIds(userId).size)
        }
        trySend(unreadIds(userId).size)
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    private fun seenKey(userId: String) = "seen_reviewed_$userId"
    private fun unreadKey(userId: String) = "unread_reviewed_$userId"

    private companion object {
        const val PREFS_NAME = "luma_review_notifications"
    }
}
