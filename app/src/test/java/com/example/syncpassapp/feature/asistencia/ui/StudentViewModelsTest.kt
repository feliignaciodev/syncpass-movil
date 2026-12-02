package com.example.syncpassapp.feature.asistencia.ui

import androidx.lifecycle.SavedStateHandle
import com.example.syncpassapp.core.database.local.entities.ClaseEntity
import com.example.syncpassapp.core.database.local.entities.UsuarioEntity
import com.example.syncpassapp.core.database.repository.UniversidadRepository
import com.example.syncpassapp.core.datasource.local.UniversidadLocalDataSource
import com.example.syncpassapp.util.FakeUniversidadDao
import com.example.syncpassapp.util.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Inicio del estudiante y cuestionario de la clase. */
class StudentViewModelsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var dao: FakeUniversidadDao
    private lateinit var repository: UniversidadRepository
    private var profesorId = 0L
    private var estudianteId = 0L
    private var claseId = 0L

    @Before
    fun setUp() = runBlocking {
        dao = FakeUniversidadDao()
        repository = UniversidadRepository(UniversidadLocalDataSource(dao))
        profesorId = repository.crearUsuario(UsuarioEntity(nombre = "Profe", email = "profe@x.cl"))
        estudianteId = repository.crearUsuario(UsuarioEntity(nombre = "Est", email = "est@x.cl"))
        claseId = repository.crearClase(
            ClaseEntity(
                nombre = "Historia", descripcion = "", profesorId = profesorId,
                cuestionarioEstructuraJson = "{\"preguntas\":[\"a\",\"b\"]}"
            )
        )
    }

    private fun TestScope.observar(flujo: kotlinx.coroutines.flow.StateFlow<*>) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flujo.collect {} }
    }

    // --- StudentHomeViewModel ---

    @Test
    fun `inicio del estudiante muestra solo las clases en que esta inscrito`() = runTest {
        repository.crearClase(
            ClaseEntity(nombre = "Otra", descripcion = "", profesorId = profesorId, cuestionarioEstructuraJson = "{}")
        )
        repository.inscribirEstudianteEnClase(estudianteId, claseId)
        val vm = StudentHomeViewModel(repository, SavedStateHandle(mapOf("estudianteId" to estudianteId)))
        observar(vm.uiState)

        val estado = vm.uiState.value
        assertEquals(estudianteId, estado.estudianteId)
        assertEquals("Est", estado.usuarioInfo?.usuario?.nombre)
        assertEquals(listOf("Historia"), estado.clases.map { it.nombre })
        assertFalse(vm.obtenerAsistenciaEstudiante(claseId).first()!!.esPresente)
    }

    @Test
    fun `inicio del estudiante acepta el id como texto y exige el argumento`() {
        assertEquals(estudianteId, StudentHomeViewModel(
            repository, SavedStateHandle(mapOf("estudianteId" to estudianteId.toString()))
        ).estudianteId)

        val error = runCatching { StudentHomeViewModel(repository, SavedStateHandle()) }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
    }

    // --- StudentQuestionnaireViewModel ---

    private fun cuestionario() = StudentQuestionnaireViewModel(
        repository,
        SavedStateHandle(mapOf("claseId" to claseId, "estudianteId" to estudianteId.toString()))
    )

    @Test
    fun `el cuestionario muestra la clase con su profesor y respuestas por defecto`() = runTest {
        val vm = cuestionario()
        observar(vm.uiState)

        val estado = vm.uiState.value
        assertEquals("Historia", estado.detalles?.clase?.nombre)
        assertEquals("Profe", estado.detalles?.profesor?.nombre)
        assertTrue(estado.esPresente)
        assertNull(estado.asistenciaActual)
        assertTrue(estado.respuesta1.isNotBlank())
    }

    @Test
    fun `presente guarda la asistencia con las respuestas en JSON`() = runTest {
        val vm = cuestionario()
        observar(vm.uiState)
        var guardado = false

        vm.onRespuesta1Changed("Sí")
        vm.onRespuesta2Changed("Mucho")
        vm.guardarEncuestaYAsistencia { guardado = true }

        val asistencia = dao.asistencias.getValue(estudianteId to claseId)
        assertTrue(guardado)
        assertTrue(asistencia.esPresente)
        assertEquals("{\"respuestas\":[\"Sí\", \"Mucho\"]}", asistencia.respuestasCuestionarioJson)
        // La UI pasa a mostrar la asistencia guardada.
        assertEquals(asistencia, vm.uiState.value.asistenciaActual)
    }

    @Test
    fun `ausente guarda la asistencia sin respuestas`() = runTest {
        val vm = cuestionario()
        observar(vm.uiState)

        vm.onEsPresenteChanged(false)
        assertFalse(vm.uiState.value.esPresente)
        vm.guardarEncuestaYAsistencia { }

        val asistencia = dao.asistencias.getValue(estudianteId to claseId)
        assertFalse(asistencia.esPresente)
        assertNull(asistencia.respuestasCuestionarioJson)
    }

    @Test
    fun `si ya hay asistencia registrada manda su estado de presencia`() = runTest {
        repository.registrarAsistenciaYCuestionario(estudianteId, claseId, esPresente = false, respuestasJson = null)
        val vm = cuestionario()
        observar(vm.uiState)

        vm.onEsPresenteChanged(true)

        assertFalse(vm.uiState.value.esPresente)
    }

    @Test
    fun `el cuestionario exige clase y estudiante`() {
        val sinClase = runCatching {
            StudentQuestionnaireViewModel(repository, SavedStateHandle(mapOf("estudianteId" to 1L)))
        }.exceptionOrNull()
        val sinEstudiante = runCatching {
            StudentQuestionnaireViewModel(repository, SavedStateHandle(mapOf("claseId" to 1L)))
        }.exceptionOrNull()

        assertTrue(sinClase is IllegalStateException)
        assertTrue(sinEstudiante is IllegalStateException)
    }
}
