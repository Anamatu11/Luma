package co.edu.fup.innovatech.luma.data.local

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionInactivityPolicyTest {
    @Test
    fun keepsSessionBeforeInactivityLimit() {
        assertFalse(
            SessionInactivityPolicy.hasExpired(
                lastInteractionAtMillis = 1_000L,
                nowMillis = 1_000L + SessionInactivityPolicy.TIMEOUT_MILLIS - 1,
            ),
        )
    }

    @Test
    fun expiresSessionAtInactivityLimit() {
        assertTrue(
            SessionInactivityPolicy.hasExpired(
                lastInteractionAtMillis = 1_000L,
                nowMillis = 1_000L + SessionInactivityPolicy.TIMEOUT_MILLIS,
            ),
        )
    }

    @Test
    fun expiresSessionWhenSystemTimeMovesBackwards() {
        assertTrue(
            SessionInactivityPolicy.hasExpired(
                lastInteractionAtMillis = 2_000L,
                nowMillis = 1_000L,
            ),
        )
    }
}
