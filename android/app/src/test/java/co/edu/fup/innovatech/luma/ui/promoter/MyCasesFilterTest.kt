package co.edu.fup.innovatech.luma.ui.promoter

import co.edu.fup.innovatech.luma.data.remote.PromoterCaseStatus
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseSummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MyCasesFilterTest {
    private val bogota = ZoneId.of("America/Bogota")

    // 00:28 UTC del 16/12 es el 15/12 a las 19:28 en Bogotá.
    private val trunkNewest = case("76dfc0d8-aaaa", "Unidad de atención La Sierra", "TRUNK", PromoterCaseStatus.SUBMITTED, "2026-12-16T00:28:00Z")
    private val trunkOlder = case("3d888024-cccc", "Unidad de atención Tacueyo", "TRUNK", PromoterCaseStatus.SUBMITTED, "2026-12-16T00:27:00Z")
    private val armReviewed = case("10c50522-bbbb", "Unidad de atención Jambalo", "RIGHT_ARM", PromoterCaseStatus.REVIEWED, "2026-12-01T22:37:00Z")
    private val legOldest = case("9a1b2c3d-dddd", "Unidad de atención Toribío", "LEFT_LEG", PromoterCaseStatus.REVIEWED, "2026-11-20T15:00:00Z")
    private val badDate = case("5e6f7a8b-eeee", "Unidad de atención Tacueyo", "TRUNK", PromoterCaseStatus.SUBMITTED, "sin fecha")

    private fun filter(cases: List<PromoterCaseSummary>, filters: CaseFilters = CaseFilters()) =
        filterCases(cases, filters, bogota)

    @Test
    fun showsOnlyTheThreeMostRecentNewestFirst() {
        val all = listOf(legOldest, badDate, armReviewed, trunkOlder, trunkNewest)
        assertEquals(listOf(trunkNewest, trunkOlder, armReviewed), filter(all))
    }

    @Test
    fun unparseableDatesGoLast() {
        assertEquals(listOf(armReviewed, badDate), filter(listOf(badDate, armReviewed)))
    }

    @Test
    fun searchMatchesCodeOrFacilityIgnoringCase() {
        val all = listOf(trunkNewest, trunkOlder, armReviewed, legOldest)
        assertEquals(listOf(armReviewed), filter(all, CaseFilters(query = "10C5")))
        assertEquals(listOf(trunkOlder), filter(all, CaseFilters(query = " tacueyo ")))
        // La búsqueda encuentra casos viejos aunque no estén entre los 3 más recientes.
        assertEquals(listOf(legOldest), filter(all, CaseFilters(query = "toribío")))
    }

    @Test
    fun zoneAndStatusFiltersCombine() {
        val all = listOf(trunkNewest, armReviewed, legOldest, badDate)
        val filters = CaseFilters(bodyZone = "TRUNK", status = PromoterCaseStatus.SUBMITTED)
        assertEquals(listOf(trunkNewest, badDate), filter(all, filters))
        assertEquals(listOf(armReviewed, legOldest), filter(all, CaseFilters(status = PromoterCaseStatus.REVIEWED)))
    }

    @Test
    fun dateFilterUsesTheLocalCaptureDay() {
        val all = listOf(trunkNewest, armReviewed, badDate)
        assertEquals(listOf(trunkNewest), filter(all, CaseFilters(date = LocalDate.of(2026, 12, 15))))
        assertEquals(emptyList<PromoterCaseSummary>(), filter(all, CaseFilters(date = LocalDate.of(2026, 12, 16))))
    }

    @Test
    fun searchAlsoMatchesNamesStoredOnThisPhone() {
        val all = listOf(trunkNewest, armReviewed)
        val names = mapOf(armReviewed.id to "María Yule Pequi")
        assertEquals(listOf(armReviewed), filterCases(all, CaseFilters(query = "yule"), bogota, patientNames = names))
        // Sin nombres locales, la búsqueda por nombre no encuentra nada.
        assertEquals(emptyList<PromoterCaseSummary>(), filter(all, CaseFilters(query = "yule")))
    }

    private fun case(id: String, facility: String, zone: String, status: PromoterCaseStatus, capturedAt: String) =
        PromoterCaseSummary(id, facility, zone, "NON_NEOPLASTIC", status, capturedAt, imageAvailable = true)
}
