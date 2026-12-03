package com.example.syncpassapp.feature.sync.ui
import com.example.syncpassapp.core.datasource.local.SyncLocalDataSource
import com.example.syncpassapp.core.datasource.remote.SyncRemoteDataSource

import com.example.syncpassapp.core.common.location.ResultadoUbicacion
import com.example.syncpassapp.core.database.local.entities.AsistenciaEntity
import com.example.syncpassapp.core.database.local.entities.EncuestaEntity
import com.example.syncpassapp.core.database.local.entities.EventoEntity
import com.example.syncpassapp.core.database.repository.SyncRepository
import com.example.syncpassapp.core.network.remote.model.ResultadoSyncResponse
import com.example.syncpassapp.util.FakeSyncApi
import com.example.syncpassapp.util.FakeSyncPassDao
import com.example.syncpassapp.util.FakeUbicacionRepository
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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SyncViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var dao: FakeSyncPassDao
    private lateinit var api: FakeSyncApi
    private lateinit var ubicacion: FakeUbicacionRepository
    private lateinit var viewModel: SyncViewModel

    @Before
    fun setUp() {
        dao = FakeSyncPassDao()
        api = FakeSyncApi()
        ubicacion = FakeUbicacionRepository()
        viewModel = SyncViewModel(
            SyncRepository(SyncRemoteDataSource(api), SyncLocalDataSource(dao)),
            ubicacion
        )
    }

    private val evento = EventoEntity(
        id = 5L, proyectoId = 1L, nombre = "Evento", fechaHora = 0L, cuposMaximos = 30,
        quorumMinimo = 1, recinto = "Sala", direccion = "Dir", latitud = -33.4489,
        longitud = -70.6693, radioMetros = 100
    )

    /** `stateIn` solo produce valores mientras hay un suscriptor. */
    private fun TestScope.observarUiState() {
        backgroundScope.launch(mainDispatcherRule.testDispatcher) {
            viewModel.uiState.collect { }
        }
    }

    private fun asistencia(uuid: String) = AsistenciaEntity(
        uuid = uuid,
        eventoId = 1L,
        participanteId = "P-0001",
        tipoParticipante = "ESTUDIANTE",
        timestamp = 1_700_000_000_000L,
        latitud = null,
        longitud = null,
        distanciaMetros = null,
        estadoValidacion = "VALIDA",
        inscritoEnSitio = false,
        registradoPor = null,
        dispositivoId = null
    )

    private fun encuesta(uuid: String) = EncuestaEntity(
        uuid = uuid,
        eventoId = 1L,
        participanteId = "P-0001",
        satisfaccion = 5,
        utilidad = 5,
        comentario = null,
        fechaEnvio = 1_700_000_000_000L
    )

    @Test
    fun `expone los contadores de pendientes`() = runTest {
        observarUiState()

        assertEquals(0, viewModel.uiState.value.totalPendientes)
        dao.insertAsistencia(asistencia("a1"))
        dao.insertAsistencia(asistencia("a2"))
        dao.insertEncuesta(encuesta("e1"))

        assertEquals(2, viewModel.uiState.value.pendientesAsistencias)
        assertEquals(1, viewModel.uiState.value.pendientesEncuestas)
        assertEquals(3, viewModel.uiState.value.totalPendientes)
    }

    @Test
    fun `sincronizar muestra aceptados duplicados y rechazados`() = runTest {
        observarUiState()
        dao.insertAsistencia(asistencia("a1"))
        dao.insertEncuesta(encuesta("e1"))
        dao.insertEncuesta(encuesta("e2"))
        api.resultadoAsistencias = ResultadoSyncResponse(listOf("a1"), emptyList(), emptyList(), 1L)
        api.resultadoEncuestas = ResultadoSyncResponse(
            emptyList(),
            listOf("e1"),
            listOf(com.example.syncpassapp.core.network.remote.model.RechazoDto("e2", "Inválida")),
            1L
        )

        viewModel.sincronizarPendientes()

        val estado = viewModel.uiState.value
        assertFalse(estado.sincronizando)
        assertFalse(estado.esError)
        assertEquals(1, estado.aceptados)
        assertEquals(1, estado.duplicados)
        assertEquals(1, estado.rechazados)
        assertEquals(1, estado.pendientesEncuestas) // el rechazado sigue pendiente
        assertEquals(0, estado.pendientesAsistencias)
    }

    @Test
    fun `sin pendientes no llama a la API y lo indica`() = runTest {
        observarUiState()

        viewModel.sincronizarPendientes()

        assertEquals("No hay registros pendientes.", viewModel.uiState.value.mensaje)
        assertTrue(api.lotesAsistencias.isEmpty())
        assertTrue(api.lotesEncuestas.isEmpty())
    }

    @Test
    fun `registrar offline crea un pendiente con ids del catalogo y sin ubicacion`() = runTest {
        observarUiState()

        viewModel.registrarAsistenciaOffline(
            eventoId = 99L,
            participanteId = "P-0099",
            tipoParticipante = "ESTUDIANTE"
        )

        val registradas = dao.getAsistenciasPendientes()
        assertEquals(1, registradas.size)
        val registro = registradas.single()
        assertEquals(99L, registro.eventoId)
        assertEquals("P-0099", registro.participanteId)
        assertEquals("SIN_UBICACION", registro.estadoValidacion)
        assertNull(registro.latitud)
        assertNull(registro.longitud)
        assertFalse(registro.sincronizado)
        assertTrue(registro.uuid.isNotBlank())
        assertEquals(1, viewModel.uiState.value.totalPendientes)
    }

    @Test
    fun `obtenerUbicacion expone el fix y deja de cargar`() = runTest {
        observarUiState()
        val fix = FakeUbicacionRepository.fix(-33.4484, -70.6693, precisionMetros = 7f)
        ubicacion.resultado = fix

        viewModel.obtenerUbicacion()

        assertFalse(viewModel.uiState.value.obteniendoUbicacion)
        assertEquals(fix, viewModel.uiState.value.ubicacion)
        assertEquals(1, ubicacion.llamadas)
    }

    @Test
    fun `mientras espera el fix el estado indica que esta obteniendo ubicacion`() = runTest {
        observarUiState()
        val pendiente = CompletableDeferred<ResultadoUbicacion>()
        ubicacion.pendiente = pendiente

        viewModel.obtenerUbicacion()

        assertTrue(viewModel.uiState.value.obteniendoUbicacion)
        assertNull(viewModel.uiState.value.ubicacion)

        pendiente.complete(ResultadoUbicacion.ServiciosDesactivados)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.obteniendoUbicacion)
        assertEquals(ResultadoUbicacion.ServiciosDesactivados, viewModel.uiState.value.ubicacion)
    }

    @Test
    fun `registrar offline con fix usa coordenadas reales distancia y estado`() = runTest {
        observarUiState()
        dao.insertEventos(listOf(evento))
        ubicacion.resultado = FakeUbicacionRepository.fix(-33.4484, -70.6693) // ≈ 56 m
        viewModel.obtenerUbicacion()

        viewModel.registrarAsistenciaOffline(eventoId = 5L, participanteId = "P-1", tipoParticipante = "ESTUDIANTE")

        val registro = dao.getAsistenciasPendientes().single()
        assertEquals("VALIDO", registro.estadoValidacion)
        assertEquals(-33.4484, registro.latitud!!, 0.0)
        assertEquals(-70.6693, registro.longitud!!, 0.0)
        assertEquals(55.6, registro.distanciaMetros!!, 0.1)
        assertEquals(
            "Asistencia guardada como pendiente. Ubicación: VALIDO (56 m del evento).",
            viewModel.uiState.value.mensaje
        )
    }

    @Test
    fun `registrar offline con fix lejano queda FUERA_DE_RADIO`() = runTest {
        observarUiState()
        dao.insertEventos(listOf(evento))
        ubicacion.resultado = FakeUbicacionRepository.fix(-33.4589, -70.6693) // ≈ 1,1 km
        viewModel.obtenerUbicacion()

        viewModel.registrarAsistenciaOffline(5L, "P-1", "ESTUDIANTE")

        assertEquals("FUERA_DE_RADIO", dao.getAsistenciasPendientes().single().estadoValidacion)
    }

    @Test
    fun `registrar offline con permiso denegado guarda SIN_UBICACION e informa el motivo`() = runTest {
        observarUiState()
        dao.insertEventos(listOf(evento))
        ubicacion.resultado = ResultadoUbicacion.SinPermiso
        viewModel.obtenerUbicacion()

        viewModel.registrarAsistenciaOffline(5L, "P-1", "ESTUDIANTE")

        val registro = dao.getAsistenciasPendientes().single()
        assertEquals("SIN_UBICACION", registro.estadoValidacion)
        assertNull(registro.latitud)
        assertNull(registro.longitud)
        assertNull(registro.distanciaMetros)
        assertTrue(viewModel.uiState.value.mensaje!!.contains("permiso de ubicación denegado"))
    }

    @Test
    fun `descargar catalogo lo guarda localmente para el registro offline`() = runTest {
        observarUiState()

        viewModel.descargarCatalogo()

        assertFalse(viewModel.uiState.value.isDownloading)
        assertFalse(viewModel.uiState.value.esError)
        assertEquals("Catálogo descargado correctamente.", viewModel.uiState.value.mensaje)
        assertEquals(1, api.llamadasCatalogo)
    }

    @Test
    fun `error de red conserva pendientes y marca el estado de error`() = runTest {
        observarUiState()
        dao.insertAsistencia(asistencia("a1"))
        api.errorAsistencias = IOException("sin red")

        viewModel.sincronizarPendientes()

        val estado = viewModel.uiState.value
        assertFalse(estado.sincronizando)
        assertTrue(estado.esError)
        assertTrue(estado.mensaje!!.contains("conservan"))
        assertEquals(1, estado.pendientesAsistencias)
        assertEquals(listOf("a1"), dao.getAsistenciasPendientes().map { it.uuid })
    }

    @Test
    fun `error sin mensaje usa el texto generico de red`() = runTest {
        observarUiState()
        dao.insertEncuesta(encuesta("e1"))
        api.errorEncuestas = IOException()

        viewModel.sincronizarPendientes()

        assertEquals(
            "Error de red. Los registros pendientes se conservan.",
            viewModel.uiState.value.mensaje
        )
        assertEquals(1, viewModel.uiState.value.pendientesEncuestas)
    }

    @Test
    fun `descargar catalogo sin red marca error y limpiar mensaje lo quita`() = runTest {
        observarUiState()
        api.errorCatalogo = IOException("Unable to resolve host")

        viewModel.descargarCatalogo()

        assertTrue(viewModel.uiState.value.esError)
        assertFalse(viewModel.uiState.value.isDownloading)
        assertEquals("Unable to resolve host", viewModel.uiState.value.mensaje)

        viewModel.limpiarMensaje()

        assertNull(viewModel.uiState.value.mensaje)
        assertFalse(viewModel.uiState.value.esError)
    }

    @Test
    fun `reportarUbicacionAlumno envia la coordenada al backend`() = runTest {
        observarUiState()
        ubicacion.resultado = FakeUbicacionRepository.fix(-33.4489, -70.6693)

        viewModel.reportarUbicacionAlumno(5L, "W-99")
        testScheduler.advanceUntilIdle()

        val reporte = api.ubicacionesReportadas.single()
        assertEquals(5L, reporte.eventoId)
        assertEquals("W-99", reporte.participanteId)
        assertFalse(viewModel.uiState.value.esError)
    }

    @Test
    fun `reportarUbicacionAlumno sin fix avisa error`() = runTest {
        observarUiState()
        ubicacion.resultado = com.example.syncpassapp.core.common.location.ResultadoUbicacion.NoDisponible

        viewModel.reportarUbicacionAlumno(5L, "W-99")
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.esError)
        assertTrue(api.ubicacionesReportadas.isEmpty())
    }
}
