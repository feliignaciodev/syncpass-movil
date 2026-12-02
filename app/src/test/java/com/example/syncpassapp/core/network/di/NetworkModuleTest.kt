package com.example.syncpassapp.core.network.di

import com.example.syncpassapp.BuildConfig
import com.example.syncpassapp.core.datasource.remote.AuthRemoteDataSource
import com.example.syncpassapp.core.network.remote.TokenAuthenticator
import com.example.syncpassapp.core.network.remote.TokenInterceptor
import com.example.syncpassapp.util.FakeSesionLocalDataSource
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cliente HTTP y Retrofit reales (los mismos que inyecta Hilt). El último interceptor hace de
 * backend falso: responde sin salir a la red y deja ver la petición exacta que se enviaría.
 */
class NetworkModuleTest {

    private val sesion = FakeSesionLocalDataSource()
    private var enviada: Request? = null

    private fun backendFalso(codigo: Int) = Interceptor { chain ->
        enviada = chain.request()
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(codigo)
            .message("x")
            .body("".toResponseBody(null))
            .build()
    }

    private fun authApi(codigo: Int) = NetworkModule.provideAuthApi(
        NetworkModule.provideRetrofit(
            NetworkModule.provideOkHttpClient(TokenInterceptor(sesion), TokenAuthenticator(sesion))
                .newBuilder()
                .addInterceptor(backendFalso(codigo))
                .build()
        )
    )

    @Test
    fun `el cliente instala el interceptor del token y el authenticator del 401`() {
        val interceptor = TokenInterceptor(sesion)
        val authenticator = TokenAuthenticator(sesion)

        val cliente = NetworkModule.provideOkHttpClient(interceptor, authenticator)

        assertTrue(interceptor in cliente.interceptors)
        assertSame(authenticator, cliente.authenticator)
    }

    @Test
    fun `retrofit apunta al backend configurado y crea las APIs`() {
        val retrofit = NetworkModule.provideRetrofit(OkHttpClient())

        assertEquals(BuildConfig.API_BASE_URL, retrofit.baseUrl().toString())
        NetworkModule.provideSyncApi(retrofit)
        NetworkModule.provideCursoApi(retrofit)
    }

    @Test
    fun `logout es POST api-auth-logout sin body con el Bearer del token a revocar`() = runBlocking {
        // Aunque ya haya otra sesión guardada, se envía el token que se está cerrando.
        sesion.guardarToken("token-de-otra-sesion")

        val revocada = AuthRemoteDataSource(authApi(204)).logout("jwt-a-revocar")

        val request = enviada!!
        assertTrue(revocada)
        assertEquals("POST", request.method)
        assertEquals("/api/auth/logout", request.url.encodedPath)
        assertEquals(listOf("Bearer jwt-a-revocar"), request.headers("Authorization"))
        assertEquals(0L, Buffer().also { request.body?.writeTo(it) }.size)
    }

    @Test
    fun `logout rechazado por el backend no cuenta como revocado`() = runBlocking {
        val revocada = AuthRemoteDataSource(authApi(401)).logout("jwt-vencido")

        assertFalse(revocada)
    }
}
