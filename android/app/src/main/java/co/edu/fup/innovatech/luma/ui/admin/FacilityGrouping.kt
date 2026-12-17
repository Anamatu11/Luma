package co.edu.fup.innovatech.luma.ui.admin

import co.edu.fup.innovatech.luma.data.remote.admin.FacilitySummary

/**
 * Municipios del Cauca según la codificación DANE (DIVIPOLA). Los 5 primeros dígitos del código
 * de habilitación REPS de una sede son el código DANE de su municipio.
 */
internal val CAUCA_MUNICIPALITIES: Map<String, String> = mapOf(
    "19001" to "Popayán", "19022" to "Almaguer", "19050" to "Argelia", "19075" to "Balboa",
    "19100" to "Bolívar", "19110" to "Buenos Aires", "19130" to "Cajibío", "19137" to "Caldono",
    "19142" to "Caloto", "19212" to "Corinto", "19256" to "El Tambo", "19290" to "Florencia",
    "19300" to "Guachené", "19318" to "Guapí", "19355" to "Inzá", "19364" to "Jambaló",
    "19392" to "La Sierra", "19397" to "La Vega", "19418" to "López de Micay",
    "19450" to "Mercaderes", "19455" to "Miranda", "19473" to "Morales", "19513" to "Padilla",
    "19517" to "Páez", "19532" to "Patía", "19533" to "Piamonte", "19548" to "Piendamó - Tunía",
    "19573" to "Puerto Tejada", "19585" to "Puracé", "19622" to "Rosas",
    "19693" to "San Sebastián", "19698" to "Santander de Quilichao", "19701" to "Santa Rosa",
    "19743" to "Silvia", "19760" to "Sotará", "19780" to "Suárez", "19785" to "Sucre",
    "19807" to "Timbío", "19809" to "Timbiquí", "19821" to "Toribío", "19824" to "Totoró",
    "19845" to "Villa Rica",
)

/** Clave del grupo de sedes sin municipio; la pantalla la muestra traducida. */
internal const val UNKNOWN_MUNICIPALITY = "Sin municipio identificado"

/** Municipio de una sede a partir de su código REPS, o null si no se puede identificar. */
internal fun municipalityFor(healthFacilityCode: String?): String? =
    healthFacilityCode?.trim()?.takeIf { it.length >= 5 }?.let { CAUCA_MUNICIPALITIES[it.take(5)] }

data class Totals(
    val received: Int,
    val pendingReview: Int,
    val reviewed: Int,
    val confirmed: Int,
    val corrected: Int,
) {
    companion object {
        fun of(facilities: List<FacilitySummary>) = Totals(
            received = facilities.sumOf { it.received },
            pendingReview = facilities.sumOf { it.pendingReview },
            reviewed = facilities.sumOf { it.reviewed },
            confirmed = facilities.sumOf { it.confirmed },
            corrected = facilities.sumOf { it.corrected },
        )
    }
}

data class MunicipalityGroup(
    val municipality: String,
    val totals: Totals,
    val facilities: List<FacilitySummary>,
)

/** Agrupa por municipio, de mayor a menor número de casos recibidos. */
internal fun groupByMunicipality(facilities: List<FacilitySummary>): List<MunicipalityGroup> =
    facilities
        .groupBy { municipalityFor(it.healthFacilityCode) ?: UNKNOWN_MUNICIPALITY }
        .map { (municipality, sites) ->
            MunicipalityGroup(
                municipality = municipality,
                totals = Totals.of(sites),
                facilities = sites.sortedByDescending { it.received },
            )
        }
        .sortedWith(
            compareBy<MunicipalityGroup> { it.municipality == UNKNOWN_MUNICIPALITY }
                .thenByDescending { it.totals.received }
                .thenBy { it.municipality },
        )
