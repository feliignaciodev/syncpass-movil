package com.example.syncpassapp.feature.clases.ui

import androidx.lifecycle.SavedStateHandle
import com.example.syncpassapp.core.database.local.entities.ClaseEntity
import com.example.syncpassapp.core.database.repository.UniversidadRepository
import com.example.syncpassapp.core.datasource.local.UniversidadLocalDataSource
import com.example.syncpassapp.util.FakeUniversidadDao
import com.example.syncpassapp.util.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SessionEditViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var dao: FakeUniversidadDao
    private lateinit var repository: UniversidadRepository

    @Before
    fun setUp() {
        dao = FakeUniversidadDao()
        repository = UniversidadRepository(UniversidadLocalDataSource(dao))
    }

    private suspend fun clase(): Long = repository.crearClase(
        ClaseEntity(
            nombre = "Álgebra", descripcion = "Lunes", profesorId = 10L,
            cuestionarioEstructuraJson = "{\"preguntas\":[]}", estado = "EN_CURSO", remoteEventoId = 77L
        )
    )

    private fun viewModel(claseId: Any) =
        SessionEditViewModel(repository, SavedStateHandle(mapOf("claseId" to claseId)))

    @Test
    fun `carga la clase en el formulario`() = runTest {
        val id = clase()

        val estado = viewModel(id).uiState.value

        assertFalse(estado.isLoading)
        assertEquals("Álgebra", estado.nombre)
        assertEquals("Lunes", estado.descripcion)
        assertEquals("{\"preguntas\":[]}", estado.cuestionarioJson)
        assertEquals(id, estado.claseActual?.claseId)
    }

    @Test
    fun `clase inexistente termina de cargar sin datos`() = runTest {
        val estado = viewModel("99").uiState.value

        assertFalse(estado.isLoading)
        assertNull(estado.claseActual)
        assertEquals(99L, estado.claseId)
    }

    @Test
    fun `guardar actualiza nombre, descripcion y cuestionario sin perder el resto`() = runTest {
        val id = clase()
        val vm = viewModel(id)
        var guardado = false

        vm.onNombreChanged("Álgebra II")
        vm.onDescripcionChanged("Martes")
        vm.onCuestionarioJsonChanged("{\"preguntas\":[\"¿Viniste?\"]}")
        vm.guardarCambios { guardado = true }

        val enBd = dao.clases.getValue(id)
        assertEquals(true, guardado)
        assertEquals("Álgebra II", enBd.nombre)
        assertEquals("Martes", enBd.descripcion)
        assertEquals("{\"preguntas\":[\"¿Viniste?\"]}", enBd.cuestionarioEstructuraJson)
        assertEquals(10L, enBd.profesorId)
        assertEquals(77L, enBd.remoteEventoId)
    }

    @Test
    fun `sin clase cargada guardar no hace nada`() = runTest {
        val vm = viewModel(5L)
        var guardado = false

        vm.onNombreChanged("X")
        vm.guardarCambios { guardado = true }

        assertFalse(guardado)
        assertEquals(0, dao.clases.size)
    }

    @Test(expected = IllegalStateException::class)
    fun `sin claseId no se puede editar`() {
        SessionEditViewModel(repository, SavedStateHandle())
    }
}
