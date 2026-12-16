package co.edu.fup.innovatech.luma.ui.admin

import co.edu.fup.innovatech.luma.data.remote.admin.AdminUser
import co.edu.fup.innovatech.luma.data.remote.admin.AdminUserChangesDto
import co.edu.fup.innovatech.luma.data.remote.admin.AdminUserDto
import co.edu.fup.innovatech.luma.domain.model.UserRole
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsersScreenTest {
    private val users = listOf(
        AdminUser("1", "Andrés", UserRole.ADMIN, null, true, "2026-12-10T10:00:00Z"),
        AdminUser("2", "Marcela", UserRole.HEALTH_WORKER, "Puesto de salud Jambaló", true, "2026-12-14T10:00:00Z"),
        AdminUser("3", "Sofía Caicedo", UserRole.CLINICAL_REVIEWER, null, false, "2026-12-12T10:00:00Z"),
        AdminUser("4", "Carlos Dermatólogo", UserRole.CLINICAL_REVIEWER, null, true, "2026-12-15T10:00:00Z"),
    )

    @Test
    fun filtersByRole() {
        assertEquals(4, filterUsers(users, null).size)
        assertEquals(listOf("Marcela"), filterUsers(users, UserRole.HEALTH_WORKER).map { it.displayName })
    }

    @Test
    fun searchIgnoresAccentsAndCaseAndSortsNewestFirst() {
        assertEquals(listOf("Sofía Caicedo"), searchUsers(users, null, "  SOFIA ").map { it.displayName })
        assertEquals(listOf("Carlos Dermatólogo"), searchUsers(users, null, "dermatologo").map { it.displayName })
        assertEquals(listOf("4", "2", "3", "1"), searchUsers(users, null, "").map { it.id })
        assertEquals(listOf("4", "3"), searchUsers(users, UserRole.CLINICAL_REVIEWER, "").map { it.id })
        assertEquals(emptyList<AdminUser>(), searchUsers(users, UserRole.ADMIN, "sofia"))
    }

    @Test
    fun onlyChangedFieldsAreSent() {
        assertEquals("""{"is_active":false}""", Gson().toJson(AdminUserChangesDto(null, null, false)))
        assertEquals(
            """{"role":"HEALTH_WORKER","health_facility":"Puesto de salud Jambaló"}""",
            Gson().toJson(AdminUserChangesDto("HEALTH_WORKER", "Puesto de salud Jambaló", null)),
        )
    }

    @Test
    fun unknownRoleFromTheApiIsIgnored() {
        assertNull(AdminUserDto("9", "Otro", "SUPERUSER", null, true).toDomain())
        assertEquals(UserRole.ADMIN, AdminUserDto("1", "Andrés", "ADMIN", null, true).toDomain()?.role)
    }
}
