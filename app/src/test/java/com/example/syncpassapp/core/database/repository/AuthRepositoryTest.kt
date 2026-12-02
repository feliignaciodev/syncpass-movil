package com.example.syncpassapp.core.database.repository

import com.example.syncpassapp.core.common.auth.Rol
import com.example.syncpassapp.core.datasource.remote.AuthRemoteDataSource
import com.example.syncpassapp.core.network.remote.model.LoginResponse
import com.example.syncpassapp.core.network.remote.model.UsuarioDto
import com.example.syncpassapp.util.FakeAuthApi
import com.example.syncpassapp.util.FakeSesionLocalDataSource
import com.example.syncpassapp.util.usuarioDePrueba
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class AuthRepositoryTest {

    private lateinit var api: FakeAuthApi
    private lateinit var sesion: FakeSesionLocalDataSource
    private lateinit var repository: AuthRepository

    @Before
    fun setUp() {
        api = FakeAuthApi()
        sesion = FakeSesionLocalDataSource()
        repository = AuthRepository(AuthRemoteDataSource(api), sesion)
    }

    @Test
    fun `login exitoso guarda el token y usa el rol que informa el backend`() = runTest {
        api.respuestaLogin = LoginResponse(
            token = "jwt-123",
            usuario = UsuarioDto(id = 7L, username = "ana", nombre = "Ana Pérez", rol = "VOLUNTARIO")
        )
        sesion.usuario = usuarioDePrueba("BENEFICIARIO", email = "ana@x.cl")

        val resultado = repository.login("ana@x.cl", "secreta").getOrThrow()

        assertEquals("jwt-123", sesion.token)
        assertEquals("jwt-123", resultado.accessToken)
        assertEquals("7", resultado.userInfo.userId)
        assertEquals("Ana Pérez", resultado.userInfo.name)
        assertEquals(Rol.VOLUNTARIO, resultado.userInfo.rolPrincipal)
        assertEquals("ana@x.cl", api.logins.single().username)
    }

    @Test
    fun `sin usuario en la respuesta se usan los grupos del token`() = runTest {
        api.respuestaLogin = LoginResponse(token = "jwt", usuario = null)
        sesion.usuario = usuarioDePrueba("COORDINADOR", email = "doc@x.cl")

        val info = repository.login("doc@x.cl", "x").getOrThrow().userInfo

        assertEquals(Rol.DOCENTE, info.rolPrincipal)
        assertEquals("doc@x.cl", info.email)
    }

    @Test
    fun `sin usuario ni token decodificable queda como Estudiante con el correo ingresado`() = runTest {
        api.respuestaLogin = LoginResponse(token = "jwt", usuario = null)

        val info = repository.login("nuevo@x.cl", "x").getOrThrow().userInfo

        assertEquals(listOf("BENEFICIARIO"), info.groups)
        assertEquals("nuevo@x.cl", info.email)
        assertEquals("nuevo@x.cl", info.name)
    }

    @Test
    fun `token vacio es un error y no se guarda nada`() = runTest {
        api.respuestaLogin = LoginResponse(token = " ", usuario = null)

        val resultado = repository.login("a@x.cl", "x")

        assertTrue(resultado.isFailure)
        assertNull(sesion.token)
    }

    @Test
    fun `error de red en el login se devuelve como fallo`() = runTest {
        api.error = IOException("sin red")

        val resultado = repository.login("a@x.cl", "x")

        assertEquals("sin red", resultado.exceptionOrNull()?.message)
    }

    @Test
    fun `registro arma el DTO del backend, y confirmacion y reenvio delegan en el backend`() = runTest {
        val registrado = repository.registrar(
            email = "ana@x.cl", password = "Clave#2026", nombre = "Ana", telefono = "+56911112222"
        )
        val confirmado = repository.confirmarRegistro("ana@x.cl", "123456")
        val reenviado = repository.reenviarCodigo("ana@x.cl")

        assertEquals("ana@x.cl", registrado.getOrThrow().email)
        val enviado = api.registros.single()
        assertEquals("ana@x.cl", enviado.email)
        assertEquals("Clave#2026", enviado.password)
        assertEquals("Ana", enviado.nombre)
        assertEquals("+56911112222", enviado.telefono)
        assertTrue(confirmado.isSuccess)
        assertTrue(reenviado.isSuccess)
        assertEquals("123456", api.confirmaciones.single().codigo)
        assertEquals("ana@x.cl", api.reenvios.single().email)
    }

    @Test
    fun `registro, confirmacion y reenvio propagan el error del backend`() = runTest {
        api.error = IllegalStateException("400")

        assertTrue(repository.registrar("a@x.cl", "x", "A", "+569").isFailure)
        assertTrue(repository.confirmarRegistro("a@x.cl", "1").isFailure)
        assertTrue(repository.reenviarCodigo("a@x.cl").isFailure)
    }

    @Test
    fun `la sesion expone token, usuario y expiracion`() = runTest {
        sesion.guardarToken("jwt")
        sesion.usuario = usuarioDePrueba("ADMINISTRADOR")
        sesion.expirado = true

        assertEquals("jwt", repository.getAccessToken())
        assertEquals(Rol.ADMINISTRADOR, repository.getUserInfo()?.rolPrincipal)
        assertTrue(repository.isTokenExpired())
    }

    // --- Logout: revoca en Cognito (best-effort) y siempre borra la sesión local ---

    @Test
    fun `logout revoca el token en el servidor con Bearer y borra la sesion local`() = runTest {
        sesion.guardarToken("jwt-abc")

        val resultado = repository.logout()

        assertEquals(listOf("Bearer jwt-abc"), api.logouts)
        assertEquals(ResultadoLogout(sesionLocalBorrada = true, revocadaEnServidor = true), resultado)
        assertTrue(sesion.borrada)
        assertNull(repository.getAccessToken())
    }

    @Test
    fun `logout sin red igual borra la sesion local`() = runTest {
        sesion.guardarToken("jwt")
        api.errorLogout = IOException("Unable to resolve host")

        val resultado = repository.logout()

        assertEquals(1, api.logouts.size)
        assertTrue(resultado.sesionLocalBorrada)
        assertFalse(resultado.revocadaEnServidor)
        assertNull(sesion.token)
    }

    @Test
    fun `logout con 401 o 500 del backend igual borra la sesion local`() = runTest {
        for (codigo in listOf(401, 500)) {
            sesion.guardarToken("jwt-$codigo")
            api.codigoLogout = codigo

            val resultado = repository.logout()

            assertFalse("HTTP $codigo no es una revocación", resultado.revocadaEnServidor)
            assertTrue(resultado.sesionLocalBorrada)
            assertNull(sesion.token)
        }
        assertEquals(listOf("Bearer jwt-401", "Bearer jwt-500"), api.logouts)
    }

    @Test
    fun `logout sin token guardado no llama al backend`() = runTest {
        val resultado = repository.logout()

        assertTrue(api.logouts.isEmpty())
        assertEquals(ResultadoLogout(sesionLocalBorrada = true, revocadaEnServidor = false), resultado)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `logout no espera mas que el tiempo maximo si el servidor no responde`() = runTest {
        sesion.guardarToken("jwt")
        api.logoutSinRespuesta = true

        val resultado = repository.logout()

        assertEquals(AuthRepository.TIEMPO_MAXIMO_REVOCACION_MS, currentTime)
        assertFalse(resultado.revocadaEnServidor)
        assertTrue(resultado.sesionLocalBorrada)
    }

    @Test
    fun `logout borra la sesion antes de llamar al servidor`() = runTest {
        sesion.guardarToken("jwt")
        var tokenGuardadoDuranteLaLlamada: String? = "sin llamar"
        val apiQueObserva = object : com.example.syncpassapp.core.network.remote.AuthApi by api {
            override suspend fun logout(authorization: String): retrofit2.Response<Unit> {
                tokenGuardadoDuranteLaLlamada = sesion.token
                return api.logout(authorization)
            }
        }
        val repo = AuthRepository(AuthRemoteDataSource(apiQueObserva), sesion)

        repo.logout()

        assertNull(tokenGuardadoDuranteLaLlamada)
        assertEquals(listOf("Bearer jwt"), api.logouts)
    }

    @Test
    fun `si borrar la sesion local falla igual se intenta revocar en el servidor`() = runTest {
        sesion.guardarToken("jwt")
        sesion.errorAlBorrar = IOException("disco lleno")

        val resultado = repository.logout()

        assertFalse(resultado.sesionLocalBorrada)
        assertTrue(resultado.revocadaEnServidor)
        assertEquals(listOf("Bearer jwt"), api.logouts)
    }
}
