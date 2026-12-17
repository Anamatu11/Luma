package co.edu.fup.innovatech.luma.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import co.edu.fup.innovatech.luma.ui.components.LumaHeaderBrush
import co.edu.fup.innovatech.luma.ui.components.LumaPalette
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import co.edu.fup.innovatech.luma.data.remote.AccessTokenProvider
import co.edu.fup.innovatech.luma.data.remote.LumaCasesRepository
import co.edu.fup.innovatech.luma.data.remote.review.ClinicalReviewRepository
import co.edu.fup.innovatech.luma.data.remote.review.UnconfiguredClinicalReviewRepository
import co.edu.fup.innovatech.luma.domain.model.RoleFeature
import co.edu.fup.innovatech.luma.domain.model.UserRole
import co.edu.fup.innovatech.luma.domain.model.UserSession
import co.edu.fup.innovatech.luma.domain.model.canAccess
import co.edu.fup.innovatech.luma.ui.admin.AdminHomeScreen
import co.edu.fup.innovatech.luma.ui.capture.CaptureScreen
import co.edu.fup.innovatech.luma.ui.capture.PromoterIntakeScreen
import co.edu.fup.innovatech.luma.ui.panel.PanelScreen
import co.edu.fup.innovatech.luma.ui.promoter.PromoterHomeScreen
import co.edu.fup.innovatech.luma.ui.promoter.PromoterHomeUiState
import co.edu.fup.innovatech.luma.ui.promoter.rememberPromoterHomeState
import co.edu.fup.innovatech.luma.ui.result.ResultScreen
import co.edu.fup.innovatech.luma.ui.review.SpecialistHomeScreen
import co.edu.fup.innovatech.luma.ui.welcome.WelcomeScreen

private object Routes {
    const val SIGN_IN_REQUIRED = "acceso-requerido"
    const val HOME = "inicio"
    const val INTAKE = "ingreso"
    const val CAPTURE = "captura/{intakeId}"
    const val RESULT = "resultado/{intakeId}"
    const val PANEL = "panel"

    fun capture(intakeId: String) = "captura/$intakeId"

    fun result(intakeId: String) = "resultado/$intakeId"

    fun workspace(feature: RoleFeature) = "espacio/${feature.name}"
}

@Composable
fun LumaNavHost(
    session: UserSession? = null,
    promoterHomeState: PromoterHomeUiState = PromoterHomeUiState(),
    isOidcAuthenticated: Boolean = false,
    isAuthenticating: Boolean = false,
    authenticationError: String? = null,
    onSignIn: () -> Unit = {},
    onPasswordSignIn: (username: String, password: String) -> Unit = { _, _ -> },
    onSignOut: () -> Unit = {},
    casesRepository: LumaCasesRepository? = null,
    accessTokenProvider: AccessTokenProvider? = null,
    reviewRepository: ClinicalReviewRepository = UnconfiguredClinicalReviewRepository,
) {
    LightStatusBarIcons()
    Scaffold(containerColor = LumaPalette.ScreenBackground) { padding ->
        // Franja azul detrás de la barra de estado: continúa el encabezado de cada pantalla.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(LumaHeaderBrush),
        )
        key(session?.userId, session?.role) {
            val nav = rememberNavController()
            val roleFeatures = RoleFeature.entries.filter { feature ->
                session?.role?.canAccess(feature) == true
            }
            val startDestination = if (session == null) Routes.SIGN_IN_REQUIRED else Routes.HOME

            NavHost(
                nav,
                startDestination = startDestination,
                // El inicio de sesión ocupa la pantalla completa (su encabezado azul sube detrás de la
                // barra de estado) y maneja sus propios márgenes; las demás pantallas usan los del Scaffold.
                modifier = if (session == null) Modifier else Modifier.padding(padding),
            ) {
                composable(Routes.SIGN_IN_REQUIRED) {
                    SignInRequiredScreen(
                        isAuthenticating = isAuthenticating,
                        authenticationError = authenticationError,
                        onSignIn = onPasswordSignIn,
                    )
                }
                if (session != null) {
                    composable(Routes.HOME) {
                        if (session.role == UserRole.HEALTH_WORKER) {
                            PromoterHomeScreen(
                                session = session,
                                state = rememberPromoterHomeState(promoterHomeState, session.userId),
                                isOidcAuthenticated = isOidcAuthenticated,
                                casesRepository = casesRepository,
                                accessTokenProvider = accessTokenProvider,
                                onNewCase = {
                                    if (session.role.canAccess(RoleFeature.CAPTURE_CASE)) {
                                        nav.navigate(Routes.INTAKE)
                                    }
                                },
                                onSignIn = onSignIn,
                                onSignOut = onSignOut,
                            )
                        } else if (session.role == UserRole.ADMIN) {
                            AdminHomeScreen(
                                session = session,
                                isOidcAuthenticated = isOidcAuthenticated,
                                onSignOut = onSignOut,
                                accessTokenProvider = accessTokenProvider,
                            )
                        } else if (session.role == UserRole.CLINICAL_REVIEWER) {
                            SpecialistHomeScreen(
                                session = session,
                                isOidcAuthenticated = isOidcAuthenticated,
                                onSignIn = onSignIn,
                                onSignOut = onSignOut,
                                reviewRepository = reviewRepository,
                            )
                        } else {
                            RoleHomeScreen(
                                session = session,
                                features = roleFeatures,
                                isOidcAuthenticated = isOidcAuthenticated,
                                onSignOut = onSignOut,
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
                                onComplete = { intakeId -> nav.navigate(Routes.capture(intakeId)) },
                                onBack = { nav.popBackStack(Routes.HOME, false) },
                            )
                        }
                        composable(
                            Routes.CAPTURE,
                            arguments = listOf(navArgument("intakeId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val intakeId = requireNotNull(
                                backStackEntry.arguments?.getString("intakeId"),
                            )
                            CaptureScreen(
                                intakeId = intakeId,
                                onAnalyze = {
                                    // La foto ya quedó guardada: no se vuelve al ingreso ni a la cámara.
                                    nav.navigate(Routes.result(intakeId)) {
                                        popUpTo(Routes.HOME)
                                    }
                                },
                                onBack = { nav.popBackStack(Routes.HOME, false) },
                            )
                        }
                        composable(
                            Routes.RESULT,
                            arguments = listOf(navArgument("intakeId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val intakeId = requireNotNull(
                                backStackEntry.arguments?.getString("intakeId"),
                            )
                            ResultScreen(
                                intakeId = intakeId,
                                ownerUserId = session.userId,
                                onRetake = {
                                    nav.navigate(Routes.capture(intakeId)) {
                                        popUpTo(Routes.HOME)
                                    }
                                },
                                onBack = { nav.popBackStack(Routes.HOME, false) },
                            )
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

/** Íconos claros en la barra de estado, que queda sobre la franja azul. */
@Composable
private fun LightStatusBarIcons() {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
    }
}

@Composable
private fun SignInRequiredScreen(
    isAuthenticating: Boolean,
    authenticationError: String?,
    onSignIn: (username: String, password: String) -> Unit,
) {
    // En release no hay perfiles de prueba: el rol lo asigna LUMA en el servidor.
    WelcomeScreen(
        isAuthenticating = isAuthenticating,
        authenticationError = authenticationError,
        onSignIn = onSignIn,
    )
}
