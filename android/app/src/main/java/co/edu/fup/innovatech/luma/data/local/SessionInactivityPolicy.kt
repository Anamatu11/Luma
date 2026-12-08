package co.edu.fup.innovatech.luma.data.local

internal object SessionInactivityPolicy {
    const val TIMEOUT_MILLIS = 5 * 60 * 1000L

    fun hasExpired(lastInteractionAtMillis: Long, nowMillis: Long): Boolean =
        lastInteractionAtMillis <= 0 ||
            nowMillis < lastInteractionAtMillis ||
            nowMillis - lastInteractionAtMillis >= TIMEOUT_MILLIS
}
