package co.edu.fup.innovatech.luma.data.local

import android.content.Context
import org.json.JSONArray
import java.text.Normalizer
import java.util.Locale

data class HealthFacility(
    val code: String?,
    val providerCode: String,
    val provider: String,
    val site: String,
    val isLocalAlias: Boolean = false,
)

fun loadCaucaHealthFacilities(context: Context): List<HealthFacility> =
    context.assets.open("reps_cauca.json").bufferedReader(Charsets.UTF_8).use { reader ->
        val catalog = JSONArray(reader.readText())
        val facilities = List(catalog.length()) { index ->
            val record = catalog.getJSONObject(index)
            HealthFacility(
                code = record.getString("codigohabilitacionsede"),
                providerCode = record.getString("codigoprestador"),
                provider = record.getString("nombreprestador"),
                site = record.getString("nombresede"),
            )
        }
        val popayanESE = facilities.firstOrNull { it.providerCode == "1900107547" }
        if (
            popayanESE == null ||
            facilities.any { normalizeFacilitySearch(it.site) == "casa rosada" }
        ) {
            facilities
        } else {
            facilities + HealthFacility(
                code = null,
                providerCode = popayanESE.providerCode,
                provider = popayanESE.provider,
                site = "Casa Rosada",
                isLocalAlias = true,
            )
        }
    }

fun filterHealthFacilities(
    facilities: List<HealthFacility>,
    query: String,
): List<HealthFacility> {
    val normalizedQuery = normalizeFacilitySearch(query.trim())
    return if (normalizedQuery.isBlank()) {
        facilities
    } else {
        facilities.filter { facility ->
            normalizeFacilitySearch(
                "${facility.site} ${facility.provider} ${facility.code.orEmpty()} " +
                    facility.providerCode,
            ).contains(normalizedQuery)
        }
    }
}

private fun normalizeFacilitySearch(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace("\\p{Mn}+".toRegex(), "")
        .lowercase(Locale.ROOT)
