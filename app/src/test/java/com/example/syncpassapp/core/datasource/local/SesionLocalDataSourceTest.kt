package com.example.syncpassapp.core.datasource.local

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.example.syncpassapp.core.common.auth.Rol
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.Date

/**
 * Sesión real sobre DataStore (Preferences) escribiendo en un archivo temporal: prueba
 * [TokenDataStore] y [DataStoreSesionLocalDataSource] sin Android.
 */
class SesionLocalDataSourceTest {

    @get:Rule
    val carpeta = TemporaryFolder()

    private fun TestScope.sesion(): DataStoreSesionLocalDataSource {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            carpeta.newFile("tokens.preferences_pb").also { it.delete() }
        }
        return DataStoreSesionLocalDataSource(TokenDataStore(dataStore))
    }

    /** JWT firmado de prueba con los claims que manda Cognito. */
    private fun jwt(
        grupos: List<String> = listOf("VOLUNTARIO"),
        expira: Date = Date(System.currentTimeMillis() + 60 * 60 * 1000)
    ): String = JWT.create()
        .withSubject("sub-123")
        .withClaim("email", "vol@x.cl")
        .withClaim("name", "Vale")
        .withClaim("phone_number", "+56911112222")
        .withClaim("cognito:groups", grupos)
        .withExpiresAt(expira)
        .sign(Algorithm.HMAC256("secreto-de-prueba"))

    @Test
    fun `sin token guardado no hay usuario y la sesion se considera expirada`() = runTest {
        val sesion = sesion()

        assertNull(sesion.accessToken())
        assertNull(sesion.usuarioActual())
        assertTrue(sesion.tokenExpirado())
    }

    @Test
    fun `guarda el token y decodifica usuario, correo, telefono y rol`() = runTest {
        val sesion = sesion()
        val token = jwt(grupos = listOf("COORDINADOR"))

        sesion.guardarToken(token)

        assertEquals(token, sesion.accessToken())
        val usuario = sesion.usuarioActual()!!
        assertEquals("sub-123", usuario.userId)
        assertEquals("vol@x.cl", usuario.email)
        assertEquals("Vale", usuario.name)
        assertEquals("+56911112222", usuario.phone)
        assertEquals(Rol.DOCENTE, usuario.rolPrincipal)
        assertTrue(usuario.esPersonal)
        assertFalse(sesion.tokenExpirado())
    }

    @Test
    fun `token vencido se informa como expirado`() = runTest {
        val sesion = sesion()

        sesion.guardarToken(jwt(expira = Date(System.currentTimeMillis() - 1_000)))

        assertTrue(sesion.tokenExpirado())
    }

    @Test
    fun `token que no es JWT no tiene usuario y cuenta como expirado`() = runTest {
        val sesion = sesion()

        sesion.guardarToken("no-es-un-jwt")

        assertNull(sesion.usuarioActual())
        assertTrue(sesion.tokenExpirado())
    }

    @Test
    fun `borrar elimina access, refresh e id token`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            carpeta.newFile("otro.preferences_pb").also { it.delete() }
        }
        val tokens = TokenDataStore(dataStore)
        val sesion = DataStoreSesionLocalDataSource(tokens)
        sesion.guardarToken(jwt())
        assertTrue(tokens.getRefreshToken() != null)

        sesion.borrar()

        assertNull(tokens.getAccessToken())
        assertNull(tokens.getRefreshToken())
        assertNull(tokens.getIdToken())
        assertNull(sesion.usuarioActual())
    }

    @Test
    fun `saveTokens sin idToken conserva solo access y refresh`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            carpeta.newFile("parcial.preferences_pb").also { it.delete() }
        }
        val tokens = TokenDataStore(dataStore)

        tokens.saveTokens(accessToken = "a", refreshToken = "r", idToken = null)

        assertEquals("a", tokens.getAccessToken())
        assertEquals("r", tokens.getRefreshToken())
        assertNull(tokens.getIdToken())
        assertNull(tokens.getUserInfo())
    }
}
