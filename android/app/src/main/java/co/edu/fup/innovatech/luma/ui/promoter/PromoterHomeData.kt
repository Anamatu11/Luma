package co.edu.fup.innovatech.luma.ui.promoter

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import co.edu.fup.innovatech.luma.data.local.RoomCaseQueue
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.ZoneId

/**
 * Completa el estado de F1.1 con datos reales del teléfono: conexión, casos registrados hoy y
 * casos pendientes de envío de la cuenta con sesión.
 */
@Composable
fun rememberPromoterHomeState(base: PromoterHomeUiState, ownerUserId: String): PromoterHomeUiState {
    val context = LocalContext.current
    val queue = remember(context) { RoomCaseQueue(context) }
    val startOfDay = remember {
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    val pending by remember(ownerUserId) { queue.observePendingCount(ownerUserId) }
        .collectAsState(initial = null)
    val today by remember(ownerUserId, startOfDay) { queue.observeCreatedSince(ownerUserId, startOfDay) }
        .collectAsState(initial = null)
    val connected by remember(context) { observeConnectivity(context) }
        .collectAsState(initial = null)
    return base.copy(
        isConnected = connected,
        casesToday = today,
        pendingUploads = pending,
    )
}

private fun observeConnectivity(context: Context): Flow<Boolean> = callbackFlow {
    val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java)
    fun currentlyConnected(): Boolean = manager.getNetworkCapabilities(manager.activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            trySend(currentlyConnected())
        }

        override fun onLost(network: Network) {
            // Se perdió la red principal. No se consulta activeNetwork: en ese instante aún puede
            // devolver la red que se acaba de perder (p. ej., al activar el modo avión).
            trySend(false)
        }

        override fun onUnavailable() {
            trySend(false)
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
        }
    }
    trySend(currentlyConnected())
    manager.registerDefaultNetworkCallback(callback)
    awaitClose { manager.unregisterNetworkCallback(callback) }
}.distinctUntilChanged()
