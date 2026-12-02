package com.example.syncpassapp.core.network.remote

import com.example.syncpassapp.core.datasource.local.SesionLocalDataSource
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

/**
 * Adjunta `Authorization: Bearer <access token>` a cada petición al backend.
 *
 * El token se lee de la sesión local ([SesionLocalDataSource]); el interceptor no toca
 * DataStore directamente. No se agrega en el login (aún no hay token) ni cuando la
 * petición ya trae su propio `Authorization` (p. ej. el logout, que revoca un token
 * que ya se borró del teléfono).
 */
class TokenInterceptor @Inject constructor(
    private val sesion: SesionLocalDataSource
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        val path = originalRequest.url.encodedPath
        val esAutenticacion = path.contains("/auth/login") || path.contains("/auth/refresh")
        if (esAutenticacion || originalRequest.header(AUTHORIZATION) != null) {
            return chain.proceed(originalRequest)
        }

        // intercept() no es suspend; se lee el token de forma bloqueante (hilo de OkHttp).
        val accessToken = runBlocking { sesion.accessToken() }

        return if (!accessToken.isNullOrEmpty()) {
            val authenticatedRequest = originalRequest.newBuilder()
                .header(AUTHORIZATION, bearer(accessToken))
                .build()
            chain.proceed(authenticatedRequest)
        } else {
            chain.proceed(originalRequest)
        }
    }

    companion object {
        const val AUTHORIZATION = "Authorization"

        fun bearer(accessToken: String) = "Bearer $accessToken"
    }
}
