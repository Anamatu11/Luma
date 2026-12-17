package co.edu.fup.innovatech.luma.notifications

import co.edu.fup.innovatech.luma.ui.i18n.labelRes
import co.edu.fup.innovatech.luma.ui.i18n.AppLanguage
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

/**
 * Texto de cada línea del aviso: nombre local (o código) y acción sugerida. [text] resuelve un
 * recurso de texto con sus argumentos, en el idioma elegido en la app.
 */
internal fun reviewNotificationLine(
    case: PromoterCaseSummary,
    patientName: String?,
    text: (Int, Array<out Any>) -> String,
): String {
    val who = patientName ?: text(R.string.my_cases_case_code, arrayOf(case.id.take(8)))
    val action = text(case.suggestedAction?.labelRes() ?: R.string.notification_reviewed_default, emptyArray())
    return text(R.string.notification_line, arrayOf(who, action))
}

/**
 * Notificación del teléfono cuando el dermatólogo revisa casos del promotor. En la pantalla de
 * bloqueo solo se ve una versión pública sin nombres ni datos de salud.
 */
internal class ReviewNotifier(context: Context) {
    private val appContext = context.applicationContext

    // El aviso se arma fuera de la Activity: se usa el idioma elegido en la app, no el del sistema.
    private val localized get() = AppLanguage.wrap(appContext)

    fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun notifyReviewed(cases: List<PromoterCaseSummary>, patientNames: Map<String, String>) {
        if (cases.isEmpty() || !canNotify()) return
        ensureChannel()
        val res = localized.resources
        val lines = cases.map { case ->
            reviewNotificationLine(case, patientNames[case.id]) { id, args -> res.getString(id, *args) }
        }
        val title = res.getQuantityString(R.plurals.notification_title, cases.size, cases.size)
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
            .setContentText(res.getString(R.string.notification_public))
            .build()
        val inbox = NotificationCompat.InboxStyle().also { style -> lines.take(5).forEach(style::addLine) }
        if (lines.size > 5) inbox.setSummaryText(res.getString(R.string.notification_more, lines.size - 5))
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
        val res = localized.resources
        // Se vuelve a registrar siempre: así el nombre del canal sigue el idioma elegido.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, res.getString(R.string.notification_channel), NotificationManager.IMPORTANCE_DEFAULT)
                .apply {
                    description = res.getString(R.string.notification_channel_description)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                },
        )
    }

    private companion object {
        const val CHANNEL_ID = "case_reviews"
        const val NOTIFICATION_ID = 4101
    }
}
