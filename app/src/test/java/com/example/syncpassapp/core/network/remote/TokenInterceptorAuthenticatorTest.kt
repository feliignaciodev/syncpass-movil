package com.example.syncpassapp.core.network.remote

import com.example.syncpassapp.util.FakeSesionLocalDataSource
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Dónde se adjunta el token ([TokenInterceptor]) y cómo se maneja un 401 ([TokenAuthenticator]).
 * Se usa un OkHttpClient real cuyo último interceptor responde sin salir a la red.
 */
class TokenInterceptorAuthenticatorTest {

    private lateinit var sesion: FakeSesionLocalDataSource
    private val enviadas = mutableListOf<Request>()

    @Before
    fun setUp() {
        sesion = FakeSesionLocalDataSource()
    }

    /** Servidor falso: guarda la petición tal como salió del interceptor y responde [codigo]. */
    private fun servidor(codigo: Int = 200) = Interceptor { chain ->
        enviadas += chain.request()
        respuesta(chain.request(), codigo)
    }

    private fun respuesta(request: Request, codigo: Int) = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(codigo)
        .message("x")
        .body("".toResponseBody(null))
        .build()

    private fun ejecutar(request: Request) {
        OkHttpClient.Builder()
            .addInterceptor(TokenInterceptor(sesion))
            .addInterceptor(servidor())
            .build()
            .newCall(request)
            .execute()
            .close()
    }

    private fun peticion(ruta: String) = Request.Builder().url("http://localhost/$ruta").build()

    // --- TokenInterceptor ---

    @Test
    fun `adjunta Authorization Bearer con el token de la sesion`() {
        runBlocking { sesion.guardarToken("jwt-1") }

        ejecutar(peticion("api/sync/catalogo"))

        assertEquals("Bearer jwt-1", enviadas.single().header("Authorization"))
    }

    @Test
    fun `sin sesion la peticion sale sin Authorization`() {
        ejecutar(peticion("api/cursos"))

        assertNull(enviadas.single().header("Authorization"))
    }

    @Test
    fun `el login no lleva token aunque haya uno guardado`() {
        runBlocking { sesion.guardarToken("viejo") }

        ejecutar(peticion("api/auth/login"))

        assertNull(enviadas.single().header("Authorization"))
    }

    @Test
    fun `respeta el Authorization explicito del logout`() {
        runBlocking { sesion.guardarToken("token-nuevo") }

        ejecutar(
            Request.Builder().url("http://localhost/api/auth/logout")
                .header("Authorization", "Bearer token-a-revocar")
                .post(ByteArray(0).toRequestBody(null))
                .build()
        )

        assertEquals(listOf("Bearer token-a-revocar"), enviadas.single().headers("Authorization"))
    }

    // --- TokenAuthenticator (401) ---

    private fun rechazo(authorization: String?): Response {
        val request = Request.Builder().url("http://localhost/api/sync/catalogo")
            .apply { if (authorization != null) header("Authorization", authorization) }
            .build()
        return respuesta(request, 401)
    }

    @Test
    fun `401 del token guardado borra la sesion y no reintenta`() {
        runBlocking { sesion.guardarToken("jwt-revocado") }

        val reintento = TokenAuthenticator(sesion).authenticate(null, rechazo("Bearer jwt-revocado"))

        assertNull(reintento)
        assertTrue(sesion.borrada)
        assertNull(runBlocking { sesion.accessToken() })
    }

    @Test
    fun `401 de un token viejo no borra la sesion actual`() {
        runBlocking { sesion.guardarToken("jwt-nuevo") }

        val reintento = TokenAuthenticator(sesion).authenticate(null, rechazo("Bearer jwt-viejo"))

        assertNull(reintento)
        assertFalse(sesion.borrada)
        assertEquals("jwt-nuevo", runBlocking { sesion.accessToken() })
    }

    @Test
    fun `401 sin token (login con clave incorrecta) no toca la sesion`() {
        val reintento = TokenAuthenticator(sesion).authenticate(null, rechazo(null))

        assertNull(reintento)
        assertEquals(0, sesion.borrados)
    }
}
