package co.edu.fup.innovatech.luma.data.remote

import co.edu.fup.innovatech.luma.domain.model.SuggestedAction
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class LumaCasesRepositoryTest {
    private fun dto(suggestedAction: String?, status: String = "REVIEWED") = MyCaseResponseDto(
        id = "b5a2a176-8c81-4ae3-817a-daf1664a456d",
        healthFacility = "Puesto de salud El Tambo",
        bodyZone = "TRUNK",
        predictedClass = "BENIGN",
        status = status,
        capturedAt = "2026-12-15T22:37:59Z",
        imageAvailable = false,
        approxAge = 58,
        approxAgeUnit = "MONTHS",
        suggestedAction = suggestedAction,
        reviewedAt = if (suggestedAction != null) "2026-12-16T15:00:00Z" else null,
    )

    private fun repository(vararg cases: MyCaseResponseDto) = RetrofitLumaCasesRepository(
        object : LumaCasesHttpApi {
            override suspend fun currentUser(authorization: String) = error("no usado")
            override suspend fun myCases(authorization: String) = cases.toList()
            override suspend fun caseImage(authorization: String, caseId: String): ResponseBody =
                error("no usado")
        },
    )

    @Test
    fun parsesSuggestedActionAndReviewDetails() = runBlocking {
        val case = repository(dto("PRIORITY_MEDICAL_EVALUATION")).myCases("token").single()
        assertEquals(SuggestedAction.PRIORITY_MEDICAL_EVALUATION, case.suggestedAction)
        assertEquals("2026-12-16T15:00:00Z", case.reviewedAt)
        assertEquals(58, case.approxAge)
        assertEquals("MONTHS", case.approxAgeUnit)
    }

    @Test
    fun pendingCaseHasNoSuggestedAction() = runBlocking {
        val case = repository(dto(null, status = "SUBMITTED")).myCases("token").single()
        assertNull(case.suggestedAction)
        assertEquals(PromoterCaseStatus.SUBMITTED, case.status)
    }

    @Test
    fun unknownSuggestedActionIsRejected() {
        assertThrows(IOException::class.java) {
            runBlocking { repository(dto("REMITIR")).myCases("token") }
        }
    }
}
