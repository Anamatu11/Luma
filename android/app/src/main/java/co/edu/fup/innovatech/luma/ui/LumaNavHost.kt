package co.edu.fup.innovatech.luma.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import co.edu.fup.innovatech.luma.ui.capture.CaptureScreen
import co.edu.fup.innovatech.luma.ui.panel.PanelScreen
import co.edu.fup.innovatech.luma.ui.result.ResultScreen

private object Routes {
    const val CAPTURE = "captura"
    const val RESULT = "resultado"
    const val PANEL = "panel"
}

@Composable
fun LumaNavHost() {
    val nav = rememberNavController()
    Scaffold { padding ->
        NavHost(nav, startDestination = Routes.CAPTURE, modifier = Modifier.padding(padding)) {
            composable(Routes.CAPTURE) {
                CaptureScreen(
                    onAnalyze = { nav.navigate(Routes.RESULT) },
                    onOpenPanel = { nav.navigate(Routes.PANEL) },
                )
            }
            composable(Routes.RESULT) { ResultScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.PANEL) { PanelScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
