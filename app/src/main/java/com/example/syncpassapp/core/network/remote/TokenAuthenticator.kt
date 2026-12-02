package com.example.syncpassapp.core.network.remote

import com.example.syncpassapp.core.datasource.local.SesionLocalDataSource
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject

/**
 * Manejo del 401: el backend valida cada token contra Cognito, así que un 401 significa
 * que el token expiró o fue revocado (p. ej. con el logout de otro dispositivo).
 *
 * El backend no ofrece refresh, por lo que no se reintenta: se borra la sesión local y
 * la próxima vez que se abra la app se pedirá login. Solo se borra si el token rechazado
 * es el que sigue guardado; así un 401 tardío de un token viejo (como el del logout, que
 * ya se borró) no cierra una sesión nueva.
 */
class TokenAuthenticator @Inject constructor(
    private val sesion: SesionLocalDataSource
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        val tokenRechazado = response.request.header(TokenInterceptor.AUTHORIZATION)
            ?.removePrefix("Bearer ")
            ?.trim()
        runBlocking {
            if (tokenRechazado != null && tokenRechazado == sesion.accessToken()) {
                sesion.borrar()
            }
        }
        // null = no reintentar la petición.
        return null
    }
}
