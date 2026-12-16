package co.edu.fup.innovatech.luma.ui.promoter

import org.junit.Assert.assertEquals
import org.junit.Test

class PromoterProfileTest {
    @Test
    fun initialsUseTheFirstTwoWords() {
        assertEquals("PD", initials("Promotor de prueba"))
        assertEquals("AT", initials("  ana   tulande chantre "))
        assertEquals("M", initials("Marcela"))
        assertEquals("?", initials("   "))
    }
}
