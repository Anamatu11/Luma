package co.edu.fup.innovatech.luma.ui.admin

import co.edu.fup.innovatech.luma.ml.CardJson
import co.edu.fup.innovatech.luma.ml.CardJson.array
import co.edu.fup.innovatech.luma.ml.CardJson.obj
import co.edu.fup.innovatech.luma.ml.CardJson.string
import com.google.gson.JsonObject

/** Modelo empaquetado en la app, leído de su tarjeta. */
data class InstalledModel(
    val kind: String,
    val name: String,
    val date: String,
    val approved: Boolean,
    val gateReason: String,
    val sizeMb: Float?,
    val outputs: List<String>,
)

/** Versión evaluada por la Compuerta, del historial de la canalización. */
data class ModelVersion(
    val name: String,
    val date: String,
    val approved: Boolean,
    val inUse: Boolean,
    val gap: Float?,
    val sensitivity: Map<String, Float>,
    val plainReason: String,
    /** Cómo se evaluó (datos y regla de decisión), para no comparar cifras incomparables. */
    val evaluation: String,
    val comparable: Boolean,
)

data class ModelHistory(val note: String?, val versions: List<ModelVersion>)

internal fun parseInstalledModel(kind: String, json: String): InstalledModel {
    val root = CardJson.parseRoot(json, "del modelo")
    val gate = root.obj("gate")
    return InstalledModel(
        kind = kind,
        name = root.string("model"),
        date = root.string("date"),
        approved = gate.string("status") == "publishable",
        gateReason = gate.string("reason"),
        sizeMb = root.optFloat("size_mb"),
        outputs = root.array("output").map { it.asString },
    )
}

/** Historial de la más reciente a la más antigua. */
internal fun parseModelHistory(json: String): ModelHistory {
    val root = CardJson.parseRoot(json, "del historial de modelos")
    val versions = root.array("versions").map { element ->
        val version = element.asJsonObject
        ModelVersion(
            name = version.string("model"),
            date = version.string("date"),
            approved = version.string("status") == "publishable",
            inUse = version.get("in_use")?.takeIf { it.isJsonPrimitive }?.asBoolean == true,
            gap = version.optFloat("gap"),
            sensitivity = version.obj("sensitivity").entrySet().associate { (group, value) -> group to value.asFloat },
            plainReason = version.string("plain_reason"),
            evaluation = version.string("evaluation"),
            comparable = version.get("comparable")?.takeIf { it.isJsonPrimitive }?.asBoolean != false,
        )
    }.sortedByDescending { it.date }
    val note = root.get("note")?.takeIf { it.isJsonPrimitive }?.asString
    return ModelHistory(note, versions)
}

private fun JsonObject.optFloat(name: String): Float? =
    get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asFloat
