package co.edu.fup.innovatech.luma.ui.capture

import org.junit.Assert.assertTrue
import org.junit.Test

/** El aviso debe cubrir lo que exige la Ley 1581 de 2012 y el Decreto 1377 de 2013. */
class PrivacyNoticeTest {
    private val notice = PRIVACY_NOTICE_SECTIONS.joinToString("\n") { (title, body) -> "$title\n$body" }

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
}
