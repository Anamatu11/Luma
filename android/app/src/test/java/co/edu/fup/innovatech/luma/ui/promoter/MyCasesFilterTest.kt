package co.edu.fup.innovatech.luma.ui.promoter

import co.edu.fup.innovatech.luma.data.remote.PromoterCaseStatus
import co.edu.fup.innovatech.luma.data.remote.PromoterCaseSummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class MyCasesFilterTest {
    private val now = Instant.parse("2026-12-16T12:00:00Z")

    private val recentTrunk = case("76dfc0d8-aaaa", "Unidad de atención La Sierra", "TRUNK", PromoterCaseStatus.SUBMITTED, "2026-12-16T00:28:00Z")
    private val oldArm = case("10c50522-bbbb", "Unidad de atención Jambalo", "RIGHT_ARM", PromoterCaseStatus.REVIEWED, "2026-12-01T22:37:00Z")
    private val badDate = case("3d888024-cccc", "Unidad de atención Tacueyo", "TRUNK", PromoterCaseStatus.SUBMITTED, "sin fecha")
    private val all = listOf(recentTrunk, oldArm, badDate)

    @Test
    fun noFiltersKeepsEverything() {
        assertEquals(all, filterCases(all, CaseFilters(), now))
    }

    @Test
    fun searchMatchesCodeOrFacilityIgnoringCase() {
        assertEquals(listOf(oldArm), filterCases(all, CaseFilters(query = "10C5"), now))
        assertEquals(listOf(badDate), filterCases(all, CaseFilters(query = " tacueyo "), now))
    }

    @Test
    fun zoneAndStatusFiltersCombine() {
        val filters = CaseFilters(bodyZone = "TRUNK", status = PromoterCaseStatus.SUBMITTED)
        assertEquals(listOf(recentTrunk, badDate), filterCases(all, filters, now))
        assertEquals(listOf(oldArm), filterCases(all, CaseFilters(status = PromoterCaseStatus.REVIEWED), now))
    }

    @Test
    fun dateFilterExcludesOldAndUnparseableDates() {
        assertEquals(listOf(recentTrunk), filterCases(all, CaseFilters(date = CaseDateFilter.TODAY), now))
        assertEquals(listOf(recentTrunk, oldArm), filterCases(all, CaseFilters(date = CaseDateFilter.MONTH), now))
    }

    private fun case(id: String, facility: String, zone: String, status: PromoterCaseStatus, capturedAt: String) =
        PromoterCaseSummary(id, facility, zone, "NON_NEOPLASTIC", status, capturedAt, imageAvailable = true)
}
