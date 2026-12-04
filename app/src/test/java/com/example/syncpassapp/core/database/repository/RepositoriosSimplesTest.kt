package com.example.syncpassapp.core.database.repository

import com.example.syncpassapp.core.database.local.entities.AsistenciaEntity
import com.example.syncpassapp.core.datasource.local.SyncLocalDataSource
import com.example.syncpassapp.core.datasource.remote.CursoRemoteDataSource
import com.example.syncpassapp.core.datasource.remote.SyncRemoteDataSource
import com.example.syncpassapp.util.FakeConectividadLocalDataSource
import com.example.syncpassapp.util.FakeCursoApi
import com.example.syncpassapp.util.FakeNotificacionesLocalDataSource
import com.example.syncpassapp.util.FakeSyncApi
import com.example.syncpassapp.util.FakeSyncPassDao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Repositorios que delegan en un datasource: cursos, notificaciones y conectividad. */
class RepositoriosSimplesTest {

    // --- CursoRepository ---

    @Test
    fun `crearCurso arma el DTO de la API con los datos del formulario`() = runTest {
        val api = FakeCursoApi()
        val repository = CursoRepository(CursoRemoteDataSource(api))

        val resultado = repository.crearCurso(
            titulo = "Taller", descripcion = null, areaTematica = "Arte", unidadVecinal = "UV-3",
            fechaInicio = "2026-01-10", fechaTermino = "2026-02-10", estado = "ACTIVO",
            eventoNombre = "Evento inicial", fechaHora = 1_768_000_000_000L,
            cuposMaximos = 100, quorumMinimo = 10,
            recinto = "Campus", direccion = "Av. Real 1",
            latitud = -33.5225, longitud = -70.5986, radioMetros = 300
        )

        assertTrue(resultado.isSuccess)
        val enviado = api.creados.single()
        assertEquals("Taller", enviado.titulo)
        assertEquals(null, enviado.descripcion)
        assertEquals("Arte", enviado.areaTematica)
        assertEquals("2026-02-10", enviado.fechaTermino)
        assertEquals("ACTIVO", enviado.estado)
        // El datasource también expone el listado del backend.
        assertEquals(listOf("Taller"), CursoRemoteDataSource(api).listar().map { it.titulo })
    }

    @Test
    fun `crearCurso devuelve el error del backend como fallo`() = runTest {
        val api = FakeCursoApi().apply { error = IOException("sin red") }

        val resultado = CursoRepository(CursoRemoteDataSource(api)).crearCurso(
            "T", "D", "A", "U", "2026-01-01", "2026-01-02", "PLANIFICADO",
            "Evento inicial", 1_768_000_000_000L, 100, 10,
            "Campus", "Av. Real 1", -33.5225, -70.5986, 300
        )

        assertEquals("sin red", resultado.exceptionOrNull()?.message)
    }

    // --- NotificacionesRepository ---

    @Test
    fun `activar notificaciones inicia la escucha del correo y desactivar la detiene`() {
        val local = FakeNotificacionesLocalDataSource()
        val repository = NotificacionesRepositoryImpl(local)

        repository.activarPara("ana@x.cl")
        repository.desactivar()

        assertEquals(listOf("ana@x.cl"), local.escuchasIniciadas)
        assertEquals(1, local.escuchasDetenidas)
    }

    @Test
    fun `sin correo no se inicia la escucha`() {
        val local = FakeNotificacionesLocalDataSource()
        val repository = NotificacionesRepositoryImpl(local)

        repository.activarPara(null)
        repository.activarPara("  ")

        assertTrue(local.escuchasIniciadas.isEmpty())
    }

    // --- ConectividadRepository + sincronización automática de SyncRepository ---

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `cada vez que vuelve la red se suben los pendientes`() = runTest {
        val red = FakeConectividadLocalDataSource()
        val conectividad = ConectividadRepositoryImpl(red)
        val api = FakeSyncApi()
        val dao = FakeSyncPassDao()
        val sync = SyncRepository(SyncRemoteDataSource(api), SyncLocalDataSource(dao))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            sync.sincronizarCadaVezQueVuelvaLaRed(conectividad.redDisponible())
        }

        dao.insertAsistencia(asistencia("a-1"))
        api.resultadoAsistencias = FakeSyncApi.resultadoVacio().copy(aceptados = listOf("a-1"))
        red.recuperarRed()

        assertEquals(listOf("a-1"), api.lotesAsistencias.single().registros.map { it.uuid })
        assertTrue(dao.getAsistenciasPendientes().isEmpty())

        // Sin pendientes, una nueva recuperación de red no hace llamadas HTTP.
        red.recuperarRed()
        assertEquals(1, api.lotesAsistencias.size)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `si la subida automatica falla los registros quedan pendientes para la proxima vez`() = runTest {
        val red = FakeConectividadLocalDataSource()
        val api = FakeSyncApi().apply { errorAsistencias = IOException("se cayó otra vez") }
        val dao = FakeSyncPassDao()
        val sync = SyncRepository(SyncRemoteDataSource(api), SyncLocalDataSource(dao))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            sync.sincronizarCadaVezQueVuelvaLaRed(ConectividadRepositoryImpl(red).redDisponible())
        }
        dao.insertAsistencia(asistencia("a-2"))

        red.recuperarRed()
        assertEquals(1, dao.getAsistenciasPendientes().size)

        api.errorAsistencias = null
        api.resultadoAsistencias = FakeSyncApi.resultadoVacio().copy(duplicados = listOf("a-2"))
        red.recuperarRed()
        assertTrue(dao.getAsistenciasPendientes().isEmpty())
    }

    private fun asistencia(uuid: String) = AsistenciaEntity(
        uuid = uuid,
        eventoId = 1L,
        participanteId = "W-1",
        tipoParticipante = "ESTUDIANTE",
        timestamp = 1L,
        latitud = null,
        longitud = null,
        distanciaMetros = null,
        estadoValidacion = "SIN_UBICACION",
        inscritoEnSitio = true,
        registradoPor = null,
        dispositivoId = null,
        sincronizado = false
    )
}
