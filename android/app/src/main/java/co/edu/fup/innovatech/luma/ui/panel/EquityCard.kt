package co.edu.fup.innovatech.luma.ui.panel

import co.edu.fup.innovatech.luma.ml.CardJson
import co.edu.fup.innovatech.luma.ml.CardJson.array
import co.edu.fup.innovatech.luma.ml.CardJson.check
import co.edu.fup.innovatech.luma.ml.CardJson.float
import co.edu.fup.innovatech.luma.ml.CardJson.obj
import co.edu.fup.innovatech.luma.ml.CardJson.string
import co.edu.fup.innovatech.luma.ml.InvalidModelCardException
import com.google.gson.JsonObject

/** Métricas de un grupo Fitzpatrick en la Tarjeta de Equidad (intervalo de Wilson 95 %). */
data class GroupEquity(
    val group: String,
    val images: Int,
    val malignant: Int,
    val detected: Int,
    val falseNegatives: Int,
    val sensitivity: Float,
    val ciLow: Float,
    val ciHigh: Float,
    val specificity: Float,
    val inconclusiveRate: Float,
)

/**
 * Tarjeta de Equidad entregada por la canalización (`assets/equity_card.json`): sensibilidad por
 * grupo Fitzpatrick con IC 95 %, n y brecha, junto con los umbrales de la Compuerta.
 */
data class EquityCard(
    val model: String,
    val date: String,
    val evaluation: String?,
    val gateStatus: String,
    val gateReason: String,
    val gap: Float,
    val gapCiLow: Float,
    val gapCiHigh: Float,
    val minGroupSensitivity: Float,
    val maxSensitivityGap: Float,
    val minMalignantPerGroup: Int?,
    val groups: List<GroupEquity>,
) {
    val isApproved: Boolean
        get() = gateStatus == "publishable"

    /** El límite superior del IC de la brecha supera el máximo: falta evidencia para descartarla. */
    val gapUpperBoundExceedsMax: Boolean
        get() = gapCiHigh > maxSensitivityGap

    companion object {
        /** @throws InvalidModelCardException si la tarjeta no tiene lo que muestra el panel. */
        fun parse(json: String): EquityCard {
            val root = CardJson.parseRoot(json, "de equidad")
            val thresholds = root.obj("thresholds")
            val gate = root.obj("gate")
            val gapCi = gate.array("gap_ci").map { it.asFloat }
            check(gapCi.size == 2) { "El intervalo de la brecha debe tener 2 valores" }
            val groupNames = thresholds.array("groups").map { it.asString }
            val groupsJson = root.obj("groups")
            val groups = groupNames.map { name -> groupsJson.obj(name).toGroup(name) }
            check(groups.isNotEmpty()) { "La tarjeta de equidad no tiene grupos" }

            return EquityCard(
                model = root.string("model"),
                date = root.string("date"),
                evaluation = root.get("note")?.takeIf { it.isJsonPrimitive }?.asString,
                gateStatus = gate.string("status"),
                gateReason = gate.string("reason"),
                gap = gate.float("gap"),
                gapCiLow = gapCi[0],
                gapCiHigh = gapCi[1],
                minGroupSensitivity = thresholds.float("min_group_sensitivity"),
                maxSensitivityGap = thresholds.float("max_sensitivity_gap"),
                minMalignantPerGroup = thresholds.get("min_malignant_cases_per_group")
                    ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt,
                groups = groups,
            )
        }

        private fun JsonObject.toGroup(name: String): GroupEquity {
            val sensitivity = float("sensitivity")
            val ciLow = float("ci_low")
            val ciHigh = float("ci_high")
            check(ciLow <= sensitivity && sensitivity <= ciHigh) {
                "El intervalo de confianza del grupo $name no contiene la sensibilidad"
            }
            return GroupEquity(
                group = name,
                images = float("n_images").toInt(),
                malignant = float("n_malignant").toInt(),
                detected = float("detected").toInt(),
                falseNegatives = float("false_negatives").toInt(),
                sensitivity = sensitivity,
                ciLow = ciLow,
                ciHigh = ciHigh,
                specificity = float("specificity"),
                inconclusiveRate = float("inconclusive_rate"),
            )
        }
    }
}
