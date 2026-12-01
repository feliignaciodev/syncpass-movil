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
import kotlinx.coroutines.test.TestScope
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
class TeacherHomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var dao: FakeUniversidadDao
    private lateinit var repository: UniversidadRepository
    private lateinit var syncDao: FakeSyncPassDao
    private lateinit var syncRepository: SyncRepository
    private lateinit var ubicacion: FakeUbicacionRepository

    /** Evento del catálogo descargado: Santiago centro, radio 100 m. */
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

    private fun viewModel(profesorId: Long = 10L): TeacherHomeViewModel =
        TeacherHomeViewModel(
            repository,
            syncRepository,
            ubicacion,
            SavedStateHandle(mapOf("profesorId" to profesorId))
        )

    private fun TestScope.observarUiState(vm: TeacherHomeViewModel) {
        backgroundScope.launch(mainDispatcherRule.testDispatcher) {
            vm.uiState.collect { }
        }
    }

    private suspend fun crearClaseVinculada(remoteEventoId: Long? = evento.id): Long {
        syncDao.insertEventos(listOf(evento))
        return repository.crearClase(
            ClaseEntity(
                nombre = "Vinculada", descripcion = "", profesorId = 10L,
                cuestionarioEstructuraJson = "{}", estado = "EN_CURSO", remoteEventoId = remoteEventoId
            )
        )
    }

    @Test
    fun `filtro EN_CURSO solo muestra clases en curso`() = runTest {
        repository.crearClase(ClaseEntity(nombre = "A", descripcion = "", profesorId = 10L, cuestionarioEstructuraJson = "{}", estado = "EN_CURSO"))
        repository.crearClase(ClaseEntity(nombre = "B", descripcion = "", profesorId = 10L, cuestionarioEstructuraJson = "{}", estado = "FINALIZADO"))
        val vm = viewModel()
        observarUiState(vm)

        vm.cambiarFiltro("EN_CURSO")

        assertEquals(1, vm.uiState.value.clases.size)
        assertEquals("A", vm.uiState.value.clases.single().nombre)
        assertEquals("EN_CURSO", vm.uiState.value.filtroEstado)
    }

    @Test
    fun `filtro FINALIZADO solo muestra finalizadas`() = runTest {
        repository.crearClase(ClaseEntity(nombre = "A", descripcion = "", profesorId = 10L, cuestionarioEstructuraJson = "{}", estado = "EN_CURSO"))
        repository.crearClase(ClaseEntity(nombre = "B", descripcion = "", profesorId = 10L, cuestionarioEstructuraJson = "{}", estado = "FINALIZADO"))
        val vm = viewModel()
        observarUiState(vm)

        vm.cambiarFiltro("FINALIZADO")

        assertEquals(1, vm.uiState.value.clases.size)
        assertEquals("B", vm.uiState.value.clases.single().nombre)
    }

    @Test
    fun `filtro TODOS muestra todas`() = runTest {
        repository.crearClase(ClaseEntity(nombre = "A", descripcion = "", profesorId = 10L, cuestionarioEstructuraJson = "{}", estado = "EN_CURSO"))
        repository.crearClase(ClaseEntity(nombre = "B", descripcion = "", profesorId = 10L, cuestionarioEstructuraJson = "{}", estado = "FINALIZADO"))
        val vm = viewModel()
        observarUiState(vm)

        vm.cambiarFiltro("TODOS")

        assertEquals(2, vm.uiState.value.clases.size)
    }

    @Test
    fun `crearClase delega en el repositorio con el profesorId del nav`() = runTest {
        val vm = viewModel(profesorId = 10L)

        vm.crearClase("Nueva", "Desc", "{}", "EN_CURSO")

        assertEquals(1, dao.clases.size)
        assertEquals("Nueva", dao.clases.values.single().nombre)
        assertEquals(10L, dao.clases.values.single().profesorId)
    }

    @Test
    fun `profesorId fuera del nav genera error`() {
        var lanzada = false
        try {
            TeacherHomeViewModel(repository, syncRepository, ubicacion, SavedStateHandle())
        } catch (e: IllegalStateException) {
            lanzada = true
        }
        assertTrue(lanzada)
    }

    // --- Escaneo QR del docente con ubicación real ---

    @Test
    fun `QR con evento remoto y fix dentro del radio guarda VALIDO con coordenadas`() = runTest {
        val claseId = crearClaseVinculada()
        ubicacion.resultado = FakeUbicacionRepository.fix(-33.4484, -70.6693) // ≈ 56 m
        var detalle: String? = "sin llamar"

        viewModel().marcarEstudiantePresente(claseId, estudianteId = 7L) { detalle = it }

        val asistencia = syncDao.getAsistenciasPendientes().single()
        assertEquals(77L, asistencia.eventoId)
        assertEquals("W-7", asistencia.participanteId)
        assertEquals("VALIDO", asistencia.estadoValidacion)
        assertEquals(-33.4484, asistencia.latitud!!, 0.0)
        assertEquals(-70.6693, asistencia.longitud!!, 0.0)
        assertEquals(55.6, asistencia.distanciaMetros!!, 0.1)
        assertTrue(asistencia.inscritoEnSitio)
        assertFalse(asistencia.sincronizado)
        assertEquals("VALIDO (56 m del evento)", detalle)
        assertEquals(1, ubicacion.llamadas)
        // La asistencia local de la clase también queda marcada.
        assertTrue(dao.asistencias[7L to claseId]!!.esPresente)
    }

    @Test
    fun `QR con fix lejos del evento guarda FUERA_DE_RADIO`() = runTest {
        val claseId = crearClaseVinculada()
        ubicacion.resultado = FakeUbicacionRepository.fix(-33.4400, -70.6693) // ≈ 990 m

        viewModel().marcarEstudiantePresente(claseId, 7L) { }

        val asistencia = syncDao.getAsistenciasPendientes().single()
        assertEquals("FUERA_DE_RADIO", asistencia.estadoValidacion)
        assertEquals(990.0, asistencia.distanciaMetros!!, 5.0)
    }

    @Test
    fun `QR sin permiso de ubicacion guarda SIN_UBICACION sin coordenadas`() = runTest {
        val claseId = crearClaseVinculada()
        ubicacion.resultado = ResultadoUbicacion.SinPermiso
        var detalle: String? = null

        viewModel().marcarEstudiantePresente(claseId, 7L) { detalle = it }

        val asistencia = syncDao.getAsistenciasPendientes().single()
        assertEquals("SIN_UBICACION", asistencia.estadoValidacion)
        assertNull(asistencia.latitud)
        assertNull(asistencia.longitud)
        assertNull(asistencia.distanciaMetros)
        assertEquals("SIN_UBICACION (permiso de ubicación denegado)", detalle)
    }

    @Test
    fun `QR sin fix a tiempo guarda SIN_UBICACION`() = runTest {
        val claseId = crearClaseVinculada()
        ubicacion.resultado = ResultadoUbicacion.NoDisponible

        viewModel().marcarEstudiantePresente(claseId, 7L) { }

        assertEquals("SIN_UBICACION", syncDao.getAsistenciasPendientes().single().estadoValidacion)
    }

    @Test
    fun `QR en clase sin evento remoto no pide ubicacion ni crea pendiente`() = runTest {
        val claseId = crearClaseVinculada(remoteEventoId = null)
        var llamado = false
        var detalle: String? = "sin llamar"

        viewModel().marcarEstudiantePresente(claseId, 7L) {
            llamado = true
            detalle = it
        }

        assertTrue(llamado)
        assertNull(detalle)
        assertEquals(0, ubicacion.llamadas)
        assertTrue(syncDao.getAsistenciasPendientes().isEmpty())
        assertTrue(dao.asistencias[7L to claseId]!!.esPresente)
    }

    @Test
    fun `mientras se obtiene la ubicacion el estado lo indica`() = runTest {
        val claseId = crearClaseVinculada()
        val pendiente = CompletableDeferred<ResultadoUbicacion>()
        ubicacion.pendiente = pendiente
        val vm = viewModel()
        observarUiState(vm)
        var terminado = false

        vm.marcarEstudiantePresente(claseId, 7L) { terminado = true }

        assertTrue(vm.uiState.value.obteniendoUbicacion)
        assertFalse(terminado)

        pendiente.complete(FakeUbicacionRepository.fix(-33.4489, -70.6693))
        advanceUntilIdle()

        assertFalse(vm.uiState.value.obteniendoUbicacion)
        assertTrue(terminado)
        assertEquals("VALIDO", syncDao.getAsistenciasPendientes().single().estadoValidacion)
    }
}
