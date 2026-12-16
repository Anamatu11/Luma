package co.edu.fup.innovatech.luma.data.remote.review

import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.domain.model.FitzpatrickGroup
import co.edu.fup.innovatech.luma.domain.model.LesionClass
import co.edu.fup.innovatech.luma.domain.model.ReviewDraft
import co.edu.fup.innovatech.luma.domain.model.ReviewOutcome
import co.edu.fup.innovatech.luma.domain.model.SuggestedAction
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

class RetrofitClinicalReviewRepositoryTest {
    private val sampleCaseId = "550e8400-e29b-41d4-a716-446655440000"
    private val sampleReviewId = "660e8400-e29b-41d4-a716-446655440000"
    private val sampleReviewerId = "770e8400-e29b-41d4-a716-446655440000"

    private lateinit var serverSocket: ServerSocket
    private lateinit var baseUrl: String
    private val callCount = AtomicInteger(0)
    private val lastAuthHeader = AtomicReference<String?>(null)
    @Volatile private var nextStatusCode: Int = 200
    @Volatile private var running: Boolean = true

    @Before
    fun setUp() {
        serverSocket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        baseUrl = "http://127.0.0.1:${serverSocket.localPort}/"
        thread(isDaemon = true, name = "test-review-http") {
            while (running) {
                val client = try {
                    serverSocket.accept()
                } catch (_: SocketException) {
                    break
                }
                client.use { socket ->
                    val rawIn = socket.getInputStream()
                    val headerBuf = StringBuilder()
                    while (!headerBuf.endsWith("\r\n\r\n")) {
                        val b = rawIn.read()
                        if (b == -1) return@use
                        headerBuf.append(b.toChar())
                    }
                    val headerLines = headerBuf.toString().split("\r\n")
                    val requestLine = headerLines.firstOrNull().orEmpty()
                    var contentLength = 0
                    var auth: String? = null
                    for (header in headerLines.drop(1)) {
                        if (header.startsWith("Authorization:", ignoreCase = true)) {
                            auth = header.substringAfter(":").trim()
                        } else if (header.startsWith("Content-Length:", ignoreCase = true)) {
                            contentLength = header.substringAfter(":").trim().toIntOrNull() ?: 0
                        }
                    }
                    var remainingBytes = contentLength
                    val skipBuf = ByteArray(1024)
                    while (remainingBytes > 0) {
                        val r = rawIn.read(skipBuf, 0, minOf(skipBuf.size, remainingBytes))
                        if (r <= 0) break
                        remainingBytes -= r
                    }

                    callCount.incrementAndGet()
                    lastAuthHeader.set(auth)
                    val parts = requestLine.split(" ")
                    val method = parts.getOrElse(0) { "GET" }
                    val path = parts.getOrElse(1) { "/" }.substringBefore("?")
                    val code = nextStatusCode
                    val isImageRequest = method == "GET" && path.endsWith("/image")
                    val contentType: String
                    val bodyBytes: ByteArray
                    if (isImageRequest && code == 200) {
                        contentType = "image/png"
                        bodyBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
                    } else {
                        contentType = "application/json"
                        val bodyJson = when {
                            code != 200 && code != 201 -> """{"detail":"error"}"""
                            method == "GET" && path.endsWith("/queue") -> "[${sampleCaseJson()}]"
                            method == "GET" && path.contains("/cases/") -> sampleCaseJson()
                            method == "POST" && path.contains("/cases/") -> sampleReviewJson()
                            else -> "[]"
                        }
                        bodyBytes = bodyJson.toByteArray(Charsets.UTF_8)
                    }
                    val statusReason = when (code) {
                        200 -> "OK"
                        201 -> "Created"
                        401 -> "Unauthorized"
                        403 -> "Forbidden"
                        404 -> "Not Found"
                        409 -> "Conflict"
                        else -> "Error"
                    }
                    val headers =
                        "HTTP/1.1 $code $statusReason\r\n" +
                            "Content-Type: $contentType\r\n" +
                            "Content-Length: ${bodyBytes.size}\r\n" +
                            "Connection: close\r\n\r\n"
                    val out = socket.getOutputStream()
                    out.write(headers.toByteArray(Charsets.US_ASCII))
                    out.write(bodyBytes)
                    out.flush()
                }
            }
        }
    }

    @After
    fun tearDown() {
        running = false
        runCatching { serverSocket.close() }
    }

    @Test
    fun debugUnauthenticatedSessionNeverInvokesHttpApi() = runBlocking {
        val repository = RetrofitClinicalReviewRepository.createOrDefault(
            baseUrl = baseUrl,
            accessTokenProvider = AccessTokenProvider { "token-no-debe-pedirse" },
            isAuthenticatedProvider = { false },
        )

        val draft = ReviewDraft(
            caseId = sampleCaseId,
            selectedLabel = LesionClass.MALIGNANT,
            fitzpatrickGroup = FitzpatrickGroup.V_VI,
            suggestedAction = SuggestedAction.PRIORITY_MEDICAL_EVALUATION,
        )
        assertEquals(ReviewServiceResult.Unauthorized, repository.fetchPendingQueue())
        assertEquals(ReviewServiceResult.Unauthorized, repository.fetchCaseDetail(sampleCaseId))
        assertEquals(ReviewServiceResult.Unauthorized, repository.fetchCaseImage(sampleCaseId))
        assertEquals(ReviewServiceResult.Unauthorized, repository.submitReview(draft))
        assertEquals(ReviewServiceResult.Unauthorized, repository.fetchReviewedHistory())
        assertEquals(0, callCount.get())
    }

    @Test
    fun authenticatedSessionSendsBearerTokenAndParsesRealRetrofitJson() = runBlocking {
        val repository = RetrofitClinicalReviewRepository.createOrDefault(
            baseUrl = baseUrl,
            accessTokenProvider = AccessTokenProvider { "oidc-specialist-jwt" },
            isAuthenticatedProvider = { true },
        )

        nextStatusCode = 200
        val queueResult = repository.fetchPendingQueue()
        assertTrue(queueResult is ReviewServiceResult.Success)
        val cases = (queueResult as ReviewServiceResult.Success).data
        assertEquals(1, cases.size)
        assertEquals("Bearer oidc-specialist-jwt", lastAuthHeader.get())
        assertEquals(
            "${baseUrl}api/v1/cases/$sampleCaseId/image",
            cases.first().imageRemoteUrl,
        )

        nextStatusCode = 201
        val submitResult = repository.submitReview(
            ReviewDraft(
                caseId = sampleCaseId,
                selectedLabel = LesionClass.MALIGNANT,
                fitzpatrickGroup = FitzpatrickGroup.V_VI,
                suggestedAction = SuggestedAction.PRIORITY_MEDICAL_EVALUATION,
                comment = "Remisión prioritaria",
                candidateForTraining = true,
                consentResearch = true,
            ),
        )
        assertTrue(submitResult is ReviewServiceResult.Success)
        val saved = (submitResult as ReviewServiceResult.Success).data
        assertEquals(ReviewOutcome.CONFIRMED, saved.outcome)
        assertEquals(FitzpatrickGroup.V_VI, saved.fitzpatrickGroup)
        assertEquals(SuggestedAction.PRIORITY_MEDICAL_EVALUATION, saved.suggestedAction)
    }

    @Test
    fun translatesHttp401And403And409IntoTypedResults() = runBlocking {
        val repository = RetrofitClinicalReviewRepository.createOrDefault(
            baseUrl = baseUrl,
            accessTokenProvider = AccessTokenProvider { "oidc-jwt" },
            isAuthenticatedProvider = { true },
        )

        nextStatusCode = 401
        assertEquals(ReviewServiceResult.Unauthorized, repository.fetchPendingQueue())

        nextStatusCode = 403
        assertEquals(ReviewServiceResult.Forbidden, repository.fetchPendingQueue())

        nextStatusCode = 409
        val conflict = repository.submitReview(
            ReviewDraft(
                caseId = sampleCaseId,
                selectedLabel = LesionClass.BENIGN,
                fitzpatrickGroup = FitzpatrickGroup.III_IV,
                suggestedAction = SuggestedAction.PRIORITY_MEDICAL_EVALUATION,
            ),
        )
        assertTrue(conflict is ReviewServiceResult.Failure)
    }

    @Test
    fun fetchCaseImageDownloadsBytesWithBearerAndHandles404() = runBlocking {
        val repository = RetrofitClinicalReviewRepository.createOrDefault(
            baseUrl = baseUrl,
            accessTokenProvider = AccessTokenProvider { "oidc-specialist-img-jwt" },
            isAuthenticatedProvider = { true },
        )

        nextStatusCode = 200
        val imageResult = repository.fetchCaseImage(sampleCaseId)
        assertTrue(imageResult is ReviewServiceResult.Success)
        val bytes = (imageResult as ReviewServiceResult.Success).data
        assertEquals(8, bytes.size)
        assertEquals("Bearer oidc-specialist-img-jwt", lastAuthHeader.get())

        nextStatusCode = 404
        val deletedResult = repository.fetchCaseImage(sampleCaseId)
        assertTrue(deletedResult is ReviewServiceResult.Failure)
    }

    private fun sampleCaseJson() = """
        {
          "id": "$sampleCaseId",
          "health_facility": "Puesto de salud El Tambo",
          "health_facility_code": "19256001",
          "body_zone": "LEFT_ARM",
          "evolution": "FROM_1_TO_6_MONTHS",
          "evolution_amount": 3,
          "evolution_unit": "MONTHS",
          "approx_age": 50,
          "approx_age_unit": "YEARS",
          "sex": "FEMALE",
          "consent_research": true,
          "predicted_class": "MALIGNANT",
          "score_malignant": 0.78,
          "score_benign": 0.14,
          "score_non_neoplastic": 0.08,
          "model_version": "model_b_v1.3",
          "status": "SUBMITTED",
          "captured_at": "2026-12-09T14:00:00Z",
          "received_at": "2026-12-09T14:05:00Z",
          "image_available": true
        }
    """.trimIndent()

    private fun sampleReviewJson() = """
        {
          "id": "$sampleReviewId",
          "case_id": "$sampleCaseId",
          "reviewer_user_id": "$sampleReviewerId",
          "health_facility": "Puesto de salud El Tambo",
          "predicted_class": "MALIGNANT",
          "final_label": "MALIGNANT",
          "fitzpatrick_group": "V_VI",
          "outcome": "CONFIRMED",
          "suggested_action": "PRIORITY_MEDICAL_EVALUATION",
          "comment": "Remisión prioritaria",
          "candidate_for_training": true,
          "reviewed_at": "2026-12-09T15:00:00Z"
        }
    """.trimIndent()

    @Test
    fun reviewRequestSendsSuggestedActionWithApiName() {
        val json = com.google.gson.Gson().toJson(
            ReviewCreateRequestDto(
                finalLabel = "BENIGN",
                fitzpatrickGroup = "I_II",
                suggestedAction = SuggestedAction.NO_CONSULTATION_NEEDED.name,
                comment = null,
                candidateForTraining = false,
            ),
        )
        assertTrue(json.contains("\"suggested_action\":\"NO_CONSULTATION_NEEDED\""))
    }

    @Test
    fun submitWithoutSuggestedActionFailsBeforeCallingApi() = runBlocking {
        val repository = RetrofitClinicalReviewRepository.createOrDefault(
            baseUrl = baseUrl,
            accessTokenProvider = AccessTokenProvider { "oidc-jwt" },
            isAuthenticatedProvider = { true },
        )
        val result = repository.submitReview(
            ReviewDraft(
                caseId = sampleCaseId,
                selectedLabel = LesionClass.BENIGN,
                fitzpatrickGroup = FitzpatrickGroup.I_II,
            ),
        )
        assertTrue(result is ReviewServiceResult.Failure)
        assertEquals(0, callCount.get())
    }
}
