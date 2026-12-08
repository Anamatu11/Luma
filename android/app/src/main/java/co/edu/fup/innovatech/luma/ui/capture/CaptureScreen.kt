package co.edu.fup.innovatech.luma.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun CaptureScreen(onAnalyze: () -> Unit, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Captura de la lesión")
        Text("La captura guiada con cámara se incorporará en el Sprint 4.")
        Button(onClick = onAnalyze) { Text("Continuar") }
        Button(onClick = onBack) { Text("Volver al inicio") }
    }
}
