package co.edu.fup.innovatech.luma.ui.result

import co.edu.fup.innovatech.luma.domain.model.Classification
import co.edu.fup.innovatech.luma.domain.model.LesionClass

/** Variantes de la pantalla de resultado F1.6. */
enum class ResultVariant {
    /** Resultado A: posible lesión maligna; remitir con prioridad. */
    A_MALIGNANT_ALERT,

    /** Resultado B: benigna o no neoplásica; seguimiento habitual. */
    B_NO_ALERT,

    /** Resultado C: no concluyente; repetir la foto en un nuevo ingreso o remitir. */
    C_INCONCLUSIVE,
}

fun Classification.toResultVariant(): ResultVariant = when (this) {
    is Classification.Inconclusive -> ResultVariant.C_INCONCLUSIVE
    is Classification.Conclusive -> when (lesion) {
        LesionClass.MALIGNANT -> ResultVariant.A_MALIGNANT_ALERT
        LesionClass.BENIGN, LesionClass.NON_NEOPLASTIC -> ResultVariant.B_NO_ALERT
    }
}
