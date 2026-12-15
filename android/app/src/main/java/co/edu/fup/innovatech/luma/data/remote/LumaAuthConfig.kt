package co.edu.fup.innovatech.luma.data.remote

import android.net.Uri
import co.edu.fup.innovatech.luma.BuildConfig
import net.openid.appauth.AppAuthConfiguration
import net.openid.appauth.connectivity.ConnectionBuilder
import net.openid.appauth.connectivity.DefaultConnectionBuilder
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Configuración de AppAuth compartida por la pantalla de inicio de sesión y la sincronización en
 * segundo plano. Solo permite HTTP hacia el Keycloak local cuando la compilación lo habilita.
 */
internal object LumaAuthConfig {
    val isLocalDebugIssuer: Boolean
        get() {
            val issuer = Uri.parse(BuildConfig.LUMA_OIDC_ISSUER_URL)
            return BuildConfig.LUMA_ALLOW_LOCAL_HTTP_ISSUER &&
                issuer.scheme == "http" &&
                issuer.host == "localhost" &&
                issuer.port == 8080
        }

    val connectionBuilder: ConnectionBuilder = ConnectionBuilder { uri ->
        when {
            uri.scheme == "https" -> DefaultConnectionBuilder.INSTANCE.openConnection(uri)
            isLocalDebugIssuer &&
                uri.scheme == "http" &&
                uri.host == "localhost" &&
                uri.port == 8080 -> {
                (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 10_000
                    instanceFollowRedirects = false
                }
            }
            else -> throw IOException("Solo se permite HTTP para Keycloak local en debug")
        }
    }

    fun appAuthConfiguration(): AppAuthConfiguration = AppAuthConfiguration.Builder()
        .setConnectionBuilder(connectionBuilder)
        .setSkipIssuerHttpsCheck(isLocalDebugIssuer)
        .build()
}
