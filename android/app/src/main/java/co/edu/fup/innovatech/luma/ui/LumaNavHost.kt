package co.edu.fup.innovatech.luma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import co.edu.fup.innovatech.luma.domain.model.RoleFeature
import co.edu.fup.innovatech.luma.domain.model.UserRole
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.domain.model.canAccess
import co.edu.fup.innovatech.luma.ui.capture.CaptureScreen
import co.edu.fup.innovatech.luma.ui.capture.PromoterIntakeScreen
import co.edu.fup.innovatech.luma.ui.panel.PanelScreen
import co.edu.fup.innovatech.luma.ui.promoter.PromoterHomeScreen
import co.edu.fup.innovatech.luma.ui.promoter.PromoterHomeUiState
import co.edu.fup.innovatech.luma.ui.result.ResultScreen

private object Routes {
    const val SIGN_IN_REQUIRED = "acceso-requerido"
    const val HOME = "inicio"
    const val INTAKE = "ingreso"
    const val CAPTURE = "captura"
    const val RESULT = "resultado"
    const val PANEL = "panel"

    fun workspace(feature: RoleFeature) = "espacio/${feature.name}"
}

@Composable
fun LumaNavHost(
    session: UserSession? = null,
    promoterHomeState: PromoterHomeUiState = PromoterHomeUiState(),
) {
    Scaffold { padding ->
        key(session?.userId, session?.role) {
            val nav = rememberNavController()
            val roleFeatures = RoleFeature.entries.filter { feature ->
                session?.role?.canAccess(feature) == true
            }
            val startDestination = if (session == null) Routes.SIGN_IN_REQUIRED else Routes.HOME

            NavHost(
                nav,
                startDestination = startDestination,
                modifier = Modifier.padding(padding),
            ) {
                composable(Routes.SIGN_IN_REQUIRED) {
                    SignInRequiredScreen()
                }
                if (session != null) {
                    composable(Routes.HOME) {
                        if (session.role == UserRole.HEALTH_WORKER) {
                            PromoterHomeScreen(
                                session = session,
                                state = promoterHomeState,
                                onNewCase = {
                                    if (session.role.canAccess(RoleFeature.CAPTURE_CASE)) {
                                        nav.navigate(Routes.INTAKE)
                                    }
                                },
                            )
                        } else {
                            RoleHomeScreen(
                                session = session,
                                features = roleFeatures,
                                onOpenFeature = { feature ->
                                    if (session.role.canAccess(feature)) {
                                        when (feature) {
                                            RoleFeature.CAPTURE_CASE -> nav.navigate(Routes.INTAKE)
                                            RoleFeature.VIEW_EQUITY -> nav.navigate(Routes.PANEL)
                                            else -> nav.navigate(Routes.workspace(feature))
                                        }
                                    }
                                },
                            )
                        }
                    }
                    if (session.role.canAccess(RoleFeature.CAPTURE_CASE)) {
                        composable(Routes.INTAKE) {
                            PromoterIntakeScreen(
                                onComplete = { nav.navigate(Routes.CAPTURE) },
                                onBack = { nav.popBackStack(Routes.HOME, false) },
                            )
                        }
                        composable(Routes.CAPTURE) {
                            CaptureScreen(
                                onAnalyze = { nav.navigate(Routes.RESULT) },
                                onBack = { nav.popBackStack(Routes.HOME, false) },
                            )
                        }
                        composable(Routes.RESULT) {
                            ResultScreen(onBack = { nav.popBackStack(Routes.HOME, false) })
                        }
                    }
                    if (session.role.canAccess(RoleFeature.VIEW_EQUITY)) {
                        composable(Routes.PANEL) {
                            PanelScreen(onBack = { nav.popBackStack(Routes.HOME, false) })
                        }
                    }
                    roleFeatures
                        .filterNot {
                            it == RoleFeature.CAPTURE_CASE || it == RoleFeature.VIEW_EQUITY
                        }
                        .forEach { feature ->
                            composable(Routes.workspace(feature)) {
                                RoleWorkspaceScreen(
                                    feature = feature,
                                    onBack = { nav.popBackStack(Routes.HOME, false) },
                                )
                            }
                        }
                }
            }
        }
    }
}

@Composable
private fun SignInRequiredScreen() {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Inicia sesión para continuar")
        Text(
            "El proveedor de identidad aún no está configurado. No se puede seleccionar un rol " +
                "desde la aplicación.",
        )
    }
}
