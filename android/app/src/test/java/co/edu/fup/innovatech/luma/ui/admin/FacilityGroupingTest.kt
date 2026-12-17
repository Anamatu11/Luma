package co.edu.fup.innovatech.luma.ui.admin

import java.util.Locale
import co.edu.fup.innovatech.luma.testing.AppStrings
import co.edu.fup.innovatech.luma.R
import co.edu.fup.innovatech.luma.data.remote.admin.FacilitySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class FacilityGroupingTest {
    @Test
    fun everyCatalogSiteMapsToACaucaMunicipality() {
        val codes = Regex("\"codigohabilitacionsede\"\\s*:\\s*\"(\\d+)\"")
            .findAll(File("src/main/assets/reps_cauca.json").readText(Charsets.UTF_8))
            .map { it.groupValues[1] }
            .toList()

        assertEquals(120, codes.size)
        assertEquals(emptyList<String>(), codes.filter { municipalityFor(it) == null })
        assertEquals(42, CAUCA_MUNICIPALITIES.size)
    }

    @Test
    fun municipalityComesFromTheRepsCodePrefix() {
        assertEquals("Jambaló", municipalityFor("193640004006"))
        assertEquals("Toribío", municipalityFor("198210004002"))
        assertNull(municipalityFor(null))
        assertNull(municipalityFor("123"))
    }

    @Test
    fun groupsAndAddsCountsByMunicipality() {
        val groups = groupByMunicipality(
            listOf(
                summary("Sede Tacueyó", "198210004002", received = 2, pending = 1, reviewed = 1),
                summary("Sede Toribío", "198210004001", received = 3, pending = 3, reviewed = 0),
                summary("Sede Jambaló", "193640004006", received = 1, pending = 0, reviewed = 1),
                summary("Sede sin código", null, received = 9, pending = 9, reviewed = 0),
            ),
        )

        assertEquals(listOf("Toribío", "Jambaló", UNKNOWN_MUNICIPALITY), groups.map { it.municipality })
        assertEquals(Totals(received = 5, pendingReview = 4, reviewed = 1, confirmed = 1, corrected = 0), groups[0].totals)
        assertEquals("Sede Toribío", groups[0].facilities.first().healthFacility)
    }

    @Test
    fun showsTopThreeMunicipalitiesUnlessAllOrOneIsSelected() {
        val groups = groupByMunicipality(
            listOf(
                summary("A", "193640004006", received = 5, pending = 5, reviewed = 0),
                summary("B", "198210004002", received = 4, pending = 4, reviewed = 0),
                summary("C", "193920000001", received = 3, pending = 3, reviewed = 0),
                summary("D", "190010000001", received = 1, pending = 1, reviewed = 0),
            ),
        )

        assertEquals(listOf("Jambaló", "Toribío", "La Sierra"), visibleGroups(groups, null, false).map { it.municipality })
        assertEquals(4, visibleGroups(groups, null, true).size)
        assertEquals(listOf("Popayán"), visibleGroups(groups, "Popayán", false).map { it.municipality })
    }

    @Test
    fun municipalityWithoutCasesShowsNothing() {
        val groups = groupByMunicipality(listOf(summary("A", "193640004006", 1, 1, 0)))

        assertEquals(emptyList<MunicipalityGroup>(), visibleGroups(groups, "Popayán", false))
    }

    @Test
    fun dateRangeCoversWholeLocalDays() {
        val bogota = ZoneId.of("America/Bogota")
        val (from, to) = DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15)).toInstants(bogota)

        assertEquals(Instant.parse("2026-12-01T05:00:00Z"), from)
        assertEquals(Instant.parse("2026-12-16T04:59:59.999Z"), to)
    }

    @Test
    fun shortLabelsFitTheFilter() {
        val spanish = Locale.forLanguageTag("es-CO")
        val english = Locale.forLanguageTag("en-US")
        val range = DateRange(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 12, 15))
        assertEquals("16 nov – 15 dic", range.label(2026, spanish))
        assertEquals("16 Nov – 15 Dec", range.label(2026, english))
        assertEquals("1 dic 25 – 15 ene 26", DateRange(LocalDate.of(2025, 12, 1), LocalDate.of(2026, 1, 15)).label(2026, spanish))
        val nov16 = Instant.parse("2026-11-16T00:00:00Z").toEpochMilli()
        assertEquals("16 nov 2026", pickerDayLabel(nov16, spanish))
        assertEquals("16 Nov 2026", pickerDayLabel(nov16, english))
        assertEquals("1 caso", AppStrings.spanish.quantity(R.plurals.count_cases, 1, 1))
        assertEquals("3 casos", AppStrings.spanish.quantity(R.plurals.count_cases, 3, 3))
        assertEquals("3 cases", AppStrings.english.quantity(R.plurals.count_cases, 3, 3))
    }

    @Test
    fun pickerMillisAreReadAsCalendarDays() {
        val range = DateRange.fromPickerMillis(
            Instant.parse("2026-12-01T00:00:00Z").toEpochMilli(),
            Instant.parse("2026-12-15T00:00:00Z").toEpochMilli(),
        )

        assertEquals(DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15)), range)
        assertEquals(DateRange(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 12, 15)), DateRange.lastDays(30, LocalDate.of(2026, 12, 15)))
    }

    private fun summary(name: String, code: String?, received: Int, pending: Int, reviewed: Int) =
        FacilitySummary(
            healthFacility = name,
            healthFacilityCode = code,
            received = received,
            pendingReview = pending,
            reviewed = reviewed,
            confirmed = reviewed,
            corrected = 0,
            uniquePeopleLabel = "No disponible",
        )
}
