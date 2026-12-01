package com.example.syncpassapp.feature.clases.ui

import androidx.lifecycle.SavedStateHandle
import com.example.syncpassapp.core.common.location.ResultadoUbicacion
import com.example.syncpassapp.core.database.local.entities.ClaseEntity
import com.example.syncpassapp.core.database.local.entities.EventoEntity
import com.example.syncpassapp.core.database.repository.SyncRepository
import com.example.syncpassapp.core.database.repository.UniversidadRepository
import com.example.syncpassapp.core.datasource.local.SyncLocalDataSource
import com.example.syncpassapp.core.datasource.local.UniversidadLocalDataSource
import com.example.syncpassapp.core.datasource.remote.SyncRemoteDataSource
import com.example.syncpassapp.util.FakeSyncApi
import com.example.syncpassapp.util.FakeSyncPassDao
import com.example.syncpassapp.util.FakeUbicacionRepository
import com.example.syncpassapp.util.FakeUniversidadDao
import com.example.syncpassapp.util.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var dao: FakeUniversidadDao
    private lateinit var repository: UniversidadRepository
    private lateinit var syncDao: FakeSyncPassDao
    private lateinit var syncRepository: SyncRepository
    private lateinit var ubicacion: FakeUbicacionRepository

    private val evento = EventoEntity(
        id = 77L, proyectoId = 1L, nombre = "Evento", fechaHora = 0L, cuposMaximos = 30,
        quorumMinimo = 1, recinto = "Sala", direccion = "Dir", latitud = -33.4489,
        longitud = -70.6693, radioMetros = 100
    )

    @Before
    fun setUp() {
        dao = FakeUniversidadDao()
        repository = UniversidadRepository(UniversidadLocalDataSource(dao))
        syncDao = FakeSyncPassDao()
        syncRepository = SyncRepository(SyncRemoteDataSource(FakeSyncApi()), SyncLocalDataSource(syncDao))
        ubicacion = FakeUbicacionRepository()
    }

    private suspend fun crearClase(remoteEventoId: Long?): Long {
        syncDao.insertEventos(listOf(evento))
        return repository.crearClase(
            ClaseEntity(
                nombre = "Clase", descripcion = "", profesorId = 10L,
                cuestionarioEstructuraJson = "{}", remoteEventoId = remoteEventoId
            )
        )
    }

    private fun viewModel(claseId: Long) =
        SessionViewModel(repository, syncRepository, ubicacion, SavedStateHandle(mapOf("claseId" to claseId)))

    @Test
    fun `QR con evento remoto guarda la asistencia con la ubicacion validada`() = runTest {
        val claseId = crearClase(remoteEventoId = 77L)
        ubicacion.resultado = FakeUbicacionRepository.fix(-33.4489, -70.6693, precisionMetros = 4f)
        var detalle: String? = null

        viewModel(claseId).marcarEstudiantePresente(3L) { detalle = it }

        val asistencia = syncDao.getAsistenciasPendientes().single()
        assertEquals("W-3", asistencia.participanteId)
        assertEquals("VALIDO", asistencia.estadoValidacion)
        assertEquals(0.0, asistencia.distanciaMetros!!, 1e-6)
        assertEquals("VALIDO (0 m del evento)", detalle)
        assertTrue(dao.asistencias[3L to claseId]!!.esPresente)
    }

    @Test
    fun `QR con GPS desactivado guarda SIN_UBICACION`() = runTest {
        val claseId = crearClase(remoteEventoId = 77L)
        ubicacion.resultado = ResultadoUbicacion.ServiciosDesactivados
        var detalle: String? = null

        viewModel(claseId).marcarEstudiantePresente(3L) { detalle = it }

        val asistencia = syncDao.getAsistenciasPendientes().single()
        assertEquals("SIN_UBICACION", asistencia.estadoValidacion)
        assertNull(asistencia.latitud)
        assertNull(asistencia.longitud)
        assertEquals("SIN_UBICACION (la ubicación del teléfono está desactivada)", detalle)
    }

    @Test
    fun `QR en clase sin evento remoto no pide ubicacion`() = runTest {
        val claseId = crearClase(remoteEventoId = null)
        var detalle: String? = "sin llamar"

        viewModel(claseId).marcarEstudiantePresente(3L) { detalle = it }

        assertNull(detalle)
        assertEquals(0, ubicacion.llamadas)
        assertTrue(syncDao.getAsistenciasPendientes().isEmpty())
    }

    @Test
    fun `el estado indica cuando se esta obteniendo la ubicacion`() = runTest {
        val claseId = crearClase(remoteEventoId = 77L)
        val pendiente = CompletableDeferred<ResultadoUbicacion>()
        ubicacion.pendiente = pendiente
        val vm = viewModel(claseId)
        backgroundScope.launch(mainDispatcherRule.testDispatcher) { vm.uiState.collect { } }

        vm.marcarEstudiantePresente(3L) { }
        assertTrue(vm.uiState.value.obteniendoUbicacion)
        assertEquals(claseId, vm.uiState.value.claseId)

        pendiente.complete(ResultadoUbicacion.NoDisponible)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.obteniendoUbicacion)
        assertEquals("SIN_UBICACION", syncDao.getAsistenciasPendientes().single().estadoValidacion)
    }

    @Test
    fun `claseId fuera del nav genera error`() {
        var lanzada = false
        try {
            SessionViewModel(repository, syncRepository, ubicacion, SavedStateHandle())
        } catch (e: IllegalStateException) {
            lanzada = true
        }
        assertTrue(lanzada)
    }
}
