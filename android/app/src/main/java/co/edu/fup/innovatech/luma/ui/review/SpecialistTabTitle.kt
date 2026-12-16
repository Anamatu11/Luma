package co.edu.fup.innovatech.luma.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.edu.fup.innovatech.luma.ui.components.LumaPalette

/** Título de cada pestaña del Especialista, bajo el saludo azul: texto oscuro y subtítulo gris. */
@Composable
internal fun SpecialistTabTitle(title: String, subtitle: String) {
    Column(
        modifier = Modifier.padding(top = 18.dp, start = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LumaPalette.Muted)
    }
}
