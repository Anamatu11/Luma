package co.edu.fup.innovatech.luma

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import co.edu.fup.innovatech.luma.dev.DevSessionGate
import co.edu.fup.innovatech.luma.ui.LumaNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                // debug: selector de rol de prueba (src/debug).
                // release: sin sesión, la app permanece cerrada (src/release).
                DevSessionGate { session ->
                    LumaNavHost(session = session)
                }
            }
        }
    }
}
