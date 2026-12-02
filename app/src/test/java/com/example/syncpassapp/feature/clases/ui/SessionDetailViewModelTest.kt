package com.example.syncpassapp.feature.clases.ui

import androidx.lifecycle.SavedStateHandle
import com.example.syncpassapp.core.database.local.entities.ClaseEntity
import com.example.syncpassapp.core.database.local.entities.UsuarioEntity
import com.example.syncpassapp.core.database.repository.UniversidadRepository
import com.example.syncpassapp.core.datasource.local.UniversidadLocalDataSource
import com.example.syncpassapp.util.FakeUniversidadDao
import com.example.syncpassapp.util.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class SessionDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dao = FakeUniversidadDao()
    private val repository = UniversidadRepository(UniversidadLocalDataSource(dao))

    @Test
    fun `muestra la clase con su profesor y las asistencias registradas`() = runTest {
        val profe = repository.crearUsuario(UsuarioEntity(nombre = "Profe", email = "p@x.cl"))
        val est = repository.crearUsuario(UsuarioEntity(nombre = "Est", email = "e@x.cl"))
        val claseId = repository.crearClase(
            ClaseEntity(nombre = "Física", descripcion = "", profesorId = profe, cuestionarioEstructuraJson = "{}")
        )
        repository.registrarAsistenciaYCuestionario(est, claseId, esPresente = true, respuestasJson = "{}")
        val vm = SessionDetailViewModel(repository, SavedStateHandle(mapOf("claseId" to claseId.toString())))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val detalles = vm.uiState.value.detalles
        assertEquals(claseId, vm.uiState.value.claseId)
        assertEquals("Física", detalles?.clase?.nombre)
        assertEquals("Profe", detalles?.profesor?.nombre)
        assertEquals(listOf(est), detalles?.asistencias?.map { it.usuarioId })
        // La pantalla resuelve el nombre de cada estudiante a través del ViewModel.
        assertEquals("Est", vm.obtenerUsuarioConRoles(est).first()?.usuario?.nombre)
    }

    @Test
    fun `clase inexistente deja los detalles vacios`() = runTest {
        val vm = SessionDetailViewModel(repository, SavedStateHandle(mapOf("claseId" to 404L)))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertNull(vm.uiState.value.detalles)
    }

    @Test(expected = IllegalStateException::class)
    fun `sin claseId no se puede abrir el detalle`() {
        SessionDetailViewModel(repository, SavedStateHandle())
    }
}
