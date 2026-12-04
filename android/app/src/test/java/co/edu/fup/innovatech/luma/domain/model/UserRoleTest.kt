package co.edu.fup.innovatech.luma.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserRoleTest {
    @Test
    fun eachRoleOnlyReceivesItsOwnFeatures() {
        assertEquals(
            setOf(RoleFeature.CAPTURE_CASE, RoleFeature.VIEW_OWN_CASES),
            RoleFeature.entries.filterTo(mutableSetOf()) { UserRole.HEALTH_WORKER.canAccess(it) },
        )
        assertEquals(
            setOf(RoleFeature.REVIEW_CASES),
            RoleFeature.entries.filterTo(mutableSetOf()) {
                UserRole.CLINICAL_REVIEWER.canAccess(it)
            },
        )
        assertEquals(
            setOf(RoleFeature.VIEW_EQUITY, RoleFeature.MANAGE_USERS, RoleFeature.SYSTEM_SETTINGS),
            RoleFeature.entries.filterTo(mutableSetOf()) { UserRole.ADMIN.canAccess(it) },
        )
    }

    @Test
    fun roleDoesNotReceiveAnotherRolesFeatures() {
        assertFalse(UserRole.HEALTH_WORKER.canAccess(RoleFeature.MANAGE_USERS))
        assertFalse(UserRole.CLINICAL_REVIEWER.canAccess(RoleFeature.CAPTURE_CASE))
        assertFalse(UserRole.ADMIN.canAccess(RoleFeature.REVIEW_CASES))
        assertTrue(UserRole.ADMIN.canAccess(RoleFeature.VIEW_EQUITY))
    }
}
