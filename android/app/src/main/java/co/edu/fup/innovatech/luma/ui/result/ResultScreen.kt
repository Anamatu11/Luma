package co.edu.fup.innovatech.luma.ui.result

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
fun ResultScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("No se generó una clasificación: falta instalar el modelo aprobado.")
        Text("La fotografía quedó guardada cifrada para este ingreso.")
        Text("LUMA apoya el tamizaje; no reemplaza un diagnóstico médico.")
        Button(onClick = onBack) { Text("Volver") }
    }
}
