package co.edu.fup.innovatech.luma.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import co.edu.fup.innovatech.luma.MainActivity
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseSummary

/** Texto de cada línea del aviso: nombre local (o código) y acción sugerida. */
internal fun reviewNotificationLine(case: PromoterCaseSummary, patientName: String?): String {
    val who = patientName ?: "Caso ${case.id.take(8)}"
    val action = case.suggestedAction?.displayLabel ?: "Revisado por el dermatólogo"
    return "$who: $action"
}

/**
 * Notificación del teléfono cuando el dermatólogo revisa casos del promotor. En la pantalla de
 * bloqueo solo se ve una versión pública sin nombres ni datos de salud.
 */
internal class ReviewNotifier(context: Context) {
    private val appContext = context.applicationContext

    fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun notifyReviewed(cases: List<PromoterCaseSummary>, patientNames: Map<String, String>) {
        if (cases.isEmpty() || !canNotify()) return
        ensureChannel()
        val lines = cases.map { reviewNotificationLine(it, patientNames[it.id]) }
        val title = if (cases.size == 1) {
            "Caso revisado por el dermatólogo"
        } else {
            "${cases.size} casos revisados por el dermatólogo"
        }
        val openApp = PendingIntent.getActivity(
            appContext,
            0,
            Intent(appContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val publicVersion = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("LUMA")
            .setContentText("Hay casos revisados por el dermatólogo")
            .build()
        val inbox = NotificationCompat.InboxStyle().also { style -> lines.take(5).forEach(style::addLine) }
        if (lines.size > 5) inbox.setSummaryText("y ${lines.size - 5} más")
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(lines.first())
            .setStyle(inbox)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .build()
        try {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        } catch (error: SecurityException) {
            // El permiso se retiró entre la verificación y el aviso: se verá en Inicio igualmente.
        }
    }

    private fun ensureChannel() {
        val manager = appContext.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Revisiones de casos", NotificationManager.IMPORTANCE_DEFAULT)
                .apply {
                    description = "Avisa cuando el dermatólogo revisa un caso que registraste."
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                },
        )
    }

    private companion object {
        const val CHANNEL_ID = "case_reviews"
        const val NOTIFICATION_ID = 4101
    }
}
