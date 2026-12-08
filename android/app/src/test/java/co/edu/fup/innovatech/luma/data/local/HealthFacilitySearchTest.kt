package co.edu.fup.innovatech.luma.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthFacilitySearchTest {
    @Test
    fun searchByProviderRepsCodeReturnsAllProviderSites() {
        val sites = listOf(
            HealthFacility(
                code = "190010754708",
                providerCode = "1900107547",
                provider = "EMPRESA SOCIAL DEL ESTADO POPAYAN E.S.E.",
                site = "31 DE MARZO",
            ),
            HealthFacility(
                code = "190010754703",
                providerCode = "1900107547",
                provider = "EMPRESA SOCIAL DEL ESTADO POPAYAN E.S.E.",
                site = "MARIA OCCIDENTE",
            ),
            HealthFacility(
                code = "190010002301",
                providerCode = "1900100023",
                provider = "HOSPITAL SUSANA LOPEZ DE VALENCIA",
                site = "HOSPITAL SUSANA LOPEZ",
            ),
        )

        assertEquals(
            listOf("31 DE MARZO", "MARIA OCCIDENTE"),
            filterHealthFacilities(sites, "1900107547").map(HealthFacility::site),
        )
    }

    @Test
    fun searchFindsCasaRosadaLocalAliasByNameAndProviderCode() {
        val alias = HealthFacility(
            code = null,
            providerCode = "1900107547",
            provider = "EMPRESA SOCIAL DEL ESTADO POPAYAN E.S.E.",
            site = "Casa Rosada",
            isLocalAlias = true,
        )

        assertEquals(listOf(alias), filterHealthFacilities(listOf(alias), "casa rosada"))
        assertEquals(listOf(alias), filterHealthFacilities(listOf(alias), "1900107547"))
    }
}
