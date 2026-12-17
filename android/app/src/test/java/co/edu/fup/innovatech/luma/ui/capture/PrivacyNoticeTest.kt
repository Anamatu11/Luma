package co.edu.fup.innovatech.luma.ui.capture

import co.edu.fup.innovatech.luma.testing.AppStrings
import org.junit.Assert.assertTrue
import org.junit.Test

/** El aviso debe cubrir lo que exige la Ley 1581 de 2012 y el Decreto 1377 de 2013. */
class PrivacyNoticeTest {
    private val notice = noticeIn(AppStrings.spanish)

    private fun noticeIn(strings: AppStrings) =
        PRIVACY_NOTICE_SECTIONS.joinToString("\n") { (title, body) -> "${strings.get(title)}\n${strings.get(body)}" }

    private fun assertMentions(vararg phrases: String) = phrases.forEach { phrase ->
        assertTrue("El aviso debe mencionar: $phrase", notice.contains(phrase, ignoreCase = true))
    }

    @Test
    fun separatesMandatoryAndOptionalPurposes() {
        assertMentions("(obligatorio)", "(opcional)", "entrenar", "si no se autoriza, el caso se atiende igual")
    }

    @Test
    fun explainsSensitiveDataAreVoluntary() {
        assertMentions("datos sensibles", "nadie está obligado")
    }

    @Test
    fun coversMinorsAndTheirRepresentative() {
        assertMentions("menor de 18 años", "representante legal", "su opinión", "interés superior")
    }

    @Test
    fun explainsRevocationRightsAndComplaints() {
        assertMentions("retirar", "rectificar", "prueba de la autorización", "Superintendencia de Industria y Comercio")
    }

    @Test
    fun trainingNeverIncludesNameOrSignature() {
        assertMentions("nunca incluyen nombre ni firma", "nunca se envía al servidor")
    }

    @Test
    fun saysTheAppDoesNotReplaceTheDoctor() {
        assertMentions("no emite diagnósticos", "remisiones")
    }

    /** La traducción al inglés debe conservar las mismas garantías del aviso. */
    @Test
    fun englishNoticeKeepsTheSameGuarantees() {
        val english = noticeIn(AppStrings.english)
        listOf(
            "(required)", "(optional)", "sensitive data", "no one is required", "under 18",
            "legal representative", "best interests", "withdraw", "proof of the authorization",
            "Superintendence of Industry and Commerce", "never include name or signature",
            "never sent to the server", "does not issue diagnoses",
        ).forEach { phrase ->
            assertTrue("The notice must mention: $phrase", english.contains(phrase, ignoreCase = true))
        }
    }
}
