package co.edu.fup.innovatech.luma.dev

import co.edu.fup.innovatech.luma.domain.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DevSessionsTest {
    @Test
    fun thereIsExactlyOneTestSessionPerRole() {
        assertEquals(UserRole.entries.toList(), DevSessions.all.map { it.role })
    }

    @Test
    fun testSessionsAreClearlyMarkedAsDevelopment() {
        DevSessions.all.forEach { session ->
            assertTrue(session.userId.startsWith("dev-"))
            assertTrue(session.displayName.endsWith("de prueba"))
        }
        assertEquals(DevSessions.all.size, DevSessions.all.map { it.userId }.toSet().size)
    }

    @Test
    fun forRoleReturnsTheSessionOfThatRole() {
        UserRole.entries.forEach { role ->
            assertEquals(role, DevSessions.forRole(role).role)
        }
    }
}
