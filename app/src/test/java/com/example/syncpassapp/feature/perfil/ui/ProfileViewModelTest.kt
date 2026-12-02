package com.example.syncpassapp.feature.perfil.ui

import androidx.lifecycle.SavedStateHandle
import com.example.syncpassapp.core.common.auth.Rol
import com.example.syncpassapp.core.database.local.entities.UsuarioEntity
import com.example.syncpassapp.core.database.repository.AuthRepository
import com.example.syncpassapp.core.database.repository.NotificacionesRepository
import com.example.syncpassapp.core.database.repository.UniversidadRepository
import com.example.syncpassapp.core.datasource.local.UniversidadLocalDataSource
import com.example.syncpassapp.core.datasource.remote.AuthRemoteDataSource
import com.example.syncpassapp.util.FakeAuthApi
import com.example.syncpassapp.util.FakeNotificacionesRepository
import com.example.syncpassapp.util.FakeSesionLocalDataSource
import com.example.syncpassapp.util.FakeUniversidadDao
import com.example.syncpassapp.util.MainDispatcherRule
import com.example.syncpassapp.util.usuarioDePrueba
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var api: FakeAuthApi
    private lateinit var sesion: FakeSesionLocalDataSource
    private lateinit var dao: FakeUniversidadDao
    private lateinit var notificaciones: FakeNotificacionesRepository

    @Before
    fun setUp() {
        api = FakeAuthApi()
        sesion = FakeSesionLocalDataSource()
        dao = FakeUniversidadDao()
        notificaciones = FakeNotificacionesRepository()
    }

    private fun crearViewModel(
        argumentos: Map<String, Any?>,
        notificacionesRepository: NotificacionesRepository = notificaciones
    ) = ProfileViewModel(
        UniversidadRepository(UniversidadLocalDataSource(dao)),
        AuthRepository(AuthRemoteDataSource(api), sesion),
        notificacionesRepository,
        SavedStateHandle(argumentos)
    )

    @Test
    fun `muestra el usuario local y su rol de la rubrica segun el token`() = runTest {
        val id = dao.insertUsuario(UsuarioEntity(nombre = "Vale", email = "vol@x.cl"))
        sesion.usuario = usuarioDePrueba("VOLUNTARIO", email = "vol@x.cl")
        val viewModel = crearViewModel(mapOf("usuarioId" to id))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        val estado = viewModel.uiState.value
        assertEquals(id, estado.usuarioId)
        assertEquals("Vale", estado.usuarioConRoles?.usuario?.nombre)
        assertEquals(Rol.VOLUNTARIO, estado.rol)
        assertFalse(estado.cerrandoSesion)
    }

    @Test
    fun `acepta el usuarioId como texto (argumento de navegacion)`() = runTest {
        val viewModel = crearViewModel(mapOf("usuarioId" to "42"))

        assertEquals(42L, viewModel.usuarioId)
        assertNull(viewModel.uiState.value.rol)
    }

    @Test(expected = IllegalStateException::class)
    fun `sin usuarioId no se puede abrir el perfil`() {
        crearViewModel(emptyMap())
    }

    @Test
    fun `cerrar sesion apaga notificaciones, revoca en el servidor, borra el token y luego navega`() = runTest {
        sesion.guardarToken("jwt")
        val viewModel = crearViewModel(mapOf("usuarioId" to 1L))
        var navegoAlLogin = 0

        viewModel.logout { navegoAlLogin++ }

        assertEquals(1, notificaciones.desactivaciones)
        assertEquals(listOf("Bearer jwt"), api.logouts)
        assertTrue(sesion.borrada)
        assertEquals(1, navegoAlLogin)
    }

    @Test
    fun `cerrar sesion sin red igual borra el token y navega al login`() = runTest {
        sesion.guardarToken("jwt")
        api.errorLogout = IOException("sin red")
        val viewModel = crearViewModel(mapOf("usuarioId" to 1L))
        var navegoAlLogin = false

        viewModel.logout { navegoAlLogin = true }

        assertTrue(sesion.borrada)
        assertNull(sesion.token)
        assertTrue(navegoAlLogin)
    }

    @Test
    fun `si detener las notificaciones falla igual se cierra la sesion`() = runTest {
        sesion.guardarToken("jwt")
        val notificacionesQueFallan = object : NotificacionesRepository {
            override fun activarPara(email: String?) = Unit
            override fun desactivar() = throw IllegalStateException("servicio no registrado")
        }
        val viewModel = crearViewModel(mapOf("usuarioId" to 1L), notificacionesQueFallan)
        var navegoAlLogin = false

        viewModel.logout { navegoAlLogin = true }

        assertTrue(sesion.borrada)
        assertTrue(navegoAlLogin)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `mientras se espera al servidor el estado lo indica, la sesion local ya esta borrada y un segundo toque se ignora`() = runTest {
        sesion.guardarToken("jwt")
        api.logoutSinRespuesta = true
        val viewModel = crearViewModel(mapOf("usuarioId" to 1L))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        var navegaciones = 0

        viewModel.logout { navegaciones++ }

        assertTrue(viewModel.uiState.value.cerrandoSesion)
        assertTrue(sesion.borrada)
        assertEquals(0, navegaciones)

        viewModel.logout { navegaciones++ }
        advanceUntilIdle() // vence el tiempo máximo de la revocación

        assertEquals(1, navegaciones)
        assertEquals(1, api.logouts.size)
        assertFalse(viewModel.uiState.value.cerrandoSesion)
    }
}
