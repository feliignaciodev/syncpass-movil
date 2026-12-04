package com.example.syncpassapp.feature.sync.ui

import com.example.syncpassapp.core.database.repository.CursoRepository
import com.example.syncpassapp.core.database.repository.SyncRepository
import com.example.syncpassapp.core.datasource.local.SyncLocalDataSource
import com.example.syncpassapp.core.datasource.remote.CursoRemoteDataSource
import com.example.syncpassapp.core.datasource.remote.SyncRemoteDataSource
import com.example.syncpassapp.core.network.remote.model.ProyectoDto
import com.example.syncpassapp.util.FakeCursoApi
import com.example.syncpassapp.util.FakeSyncApi
import com.example.syncpassapp.util.FakeSyncPassDao
import com.example.syncpassapp.util.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class CursosRemotosViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var syncApi: FakeSyncApi
    private lateinit var cursoApi: FakeCursoApi
    private lateinit var dao: FakeSyncPassDao
    private lateinit var viewModel: CursosRemotosViewModel

    private val proyecto = ProyectoDto(
        id = 1L, titulo = "Huertos", descripcion = "", areaTematica = "Medioambiente",
        unidadVecinal = "UV-1", fechaInicio = "2026-03-01", fechaTermino = "2026-12-01", estado = "ACTIVO"
    )

    @Before
    fun setUp() {
        syncApi = FakeSyncApi()
        cursoApi = FakeCursoApi()
        dao = FakeSyncPassDao()
        viewModel = CursosRemotosViewModel(
            SyncRepository(SyncRemoteDataSource(syncApi), SyncLocalDataSource(dao)),
            CursoRepository(CursoRemoteDataSource(cursoApi)),
            com.example.syncpassapp.util.FakeUbicacionRepository()
        )
    }

    private fun crear() = viewModel.crearCurso(
        titulo = "Taller",
        descripcion = "Desc",
        areaTematica = "Educación",
        unidadVecinal = "UV-2",
        fechaInicio = "2026-04-01",
        fechaTermino = "2026-06-30",
        eventoNombre = "Evento inicial",
        recinto = "Campus",
        direccion = "Av. Real 1",
        latitud = -33.5225,
        longitud = -70.5986
    )

    @Test
    fun `descargar guarda el catalogo y avisa`() = runTest {
        syncApi.catalogo = syncApi.catalogo.copy(proyectos = listOf(proyecto))

        viewModel.descargar()

        assertEquals(listOf(1L), dao.proyectosGuardados.map { it.id })
        assertEquals("Cursos actualizados desde el servidor.", viewModel.mensaje.value)
        assertFalse(viewModel.descargando.value)
    }

    @Test
    fun `descargar sin red muestra el error`() = runTest {
        syncApi.errorCatalogo = IOException("timeout")

        viewModel.descargar()

        assertEquals("timeout", viewModel.mensaje.value)
        assertFalse(viewModel.descargando.value)
    }

    @Test
    fun `crear curso lo envia al backend con estado PLANIFICADO y refresca el catalogo`() = runTest {
        crear()

        val enviado = cursoApi.creados.single()
        assertEquals("Taller", enviado.titulo)
        assertEquals("UV-2", enviado.unidadVecinal)
        assertEquals("PLANIFICADO", enviado.estado)
        assertEquals(1, syncApi.llamadasCatalogo)
        assertEquals("Curso creado exitosamente.", viewModel.mensaje.value)
        assertFalse(viewModel.creando.value)
    }

    @Test
    fun `crear curso rechazado por el backend muestra el error y no refresca`() = runTest {
        cursoApi.error = IllegalStateException("403 Forbidden")

        crear()

        assertEquals("403 Forbidden", viewModel.mensaje.value)
        assertEquals(0, syncApi.llamadasCatalogo)
        assertFalse(viewModel.creando.value)
    }

    @Test
    fun `limpiar mensaje lo borra`() = runTest {
        crear()
        assertTrue(viewModel.mensaje.value != null)

        viewModel.limpiarMensaje()

        assertNull(viewModel.mensaje.value)
    }

    @Test
    fun `cursos y eventos empiezan vacios hasta que se observan`() {
        assertTrue(viewModel.cursos.value.isEmpty())
        assertTrue(viewModel.eventos.value.isEmpty())
    }
}
