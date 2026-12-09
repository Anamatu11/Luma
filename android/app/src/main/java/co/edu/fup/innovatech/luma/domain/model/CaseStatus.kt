package co.edu.fup.innovatech.luma.domain.model

/**
 * Ciclo de estados del caso entre el dispositivo del Promotor y la revisión clínica.
 * - [PENDING_SYNC]: solo local en la cola cifrada del teléfono.
 * - [SUBMITTED]: recibido en PostgreSQL, pendiente en la bandeja del Especialista (F2.1).
 * - [REVIEWED]: validado por un Especialista en `clinical_reviews` (F2.4).
 */
enum class CaseStatus(val displayLabel: String) {
    PENDING_SYNC("Pendiente de envío"),
    SUBMITTED("En revisión"),
    REVIEWED("Validado por dermatólogo"),
}

/** Agrupación dermatológica de fototipos Fitzpatrick empleada por LUMA y su compuerta de equidad. */
enum class FitzpatrickGroup(val code: String) {
    I_II("I–II"),
    III_IV("III–IV"),
    V_VI("V–VI"),
}