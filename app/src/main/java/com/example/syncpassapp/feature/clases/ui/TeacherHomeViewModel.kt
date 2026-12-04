package com.example.syncpassapp.feature.clases.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.syncpassapp.core.common.location.ResultadoUbicacion
import com.example.syncpassapp.core.common.navigation.argumentoLong
import com.example.syncpassapp.core.database.local.entities.ClaseEntity
import com.example.syncpassapp.core.database.repository.SyncRepository
import com.example.syncpassapp.core.database.repository.UbicacionRepository
import com.example.syncpassapp.core.database.repository.UniversidadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TeacherHomeUiState(
    val profesorId: Long = 0L,
    val clases: List<ClaseEntity> = emptyList(),
    val filtroEstado: String = "TODOS", // "TODOS", "EN_CURSO", "FINALIZADO"
    /** true mientras se obtiene la ubicación de una asistencia escaneada (máx. ~15 s). */
    val obteniendoUbicacion: Boolean = false
)

@HiltViewModel
class TeacherHomeViewModel @Inject constructor(
    private val repository: UniversidadRepository,
    private val syncRepository: SyncRepository,
    private val ubicacionRepository: UbicacionRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val profesorId: Long = savedStateHandle.argumentoLong("profesorId")

    private val _filtroEstado = MutableStateFlow("TODOS")

    /** Asistencias escaneadas que aún esperan la ubicación (el docente puede seguir escaneando). */
    private val _ubicacionesEnCurso = MutableStateFlow(0)

    val uiState: StateFlow<TeacherHomeUiState> = combine(
        repository.obtenerClasesPorProfesor(profesorId),
        _filtroEstado,
        _ubicacionesEnCurso
    ) { clases, filtro, ubicacionesEnCurso ->
        val clasesFiltradas = when (filtro) {
            "EN_CURSO" -> clases.filter { it.estado == "EN_CURSO" }
            "FINALIZADO" -> clases.filter { it.estado == "FINALIZADO" }
            else -> clases
        }
        TeacherHomeUiState(
            profesorId = profesorId,
            clases = clasesFiltradas,
            filtroEstado = filtro,
            obteniendoUbicacion = ubicacionesEnCurso > 0
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TeacherHomeUiState(profesorId = profesorId)
    )

    fun cambiarFiltro(filtro: String) {
        _filtroEstado.update { filtro }
    }

    /**
     * Marca presente al estudiante en la clase local. Si la clase está vinculada a un evento
     * remoto, además guarda la asistencia pendiente de sincronizar con la ubicación real del
     * teléfono validada contra ese evento.
     *
     * @param onSuccess recibe el resumen de la validación de ubicación, o null si la clase no
     * está vinculada a un evento remoto.
     */
    fun marcarEstudiantePresente(claseId: Long, estudianteId: Long, onSuccess: (detalleUbicacion: String?) -> Unit) {
        viewModelScope.launch {
            repository.registrarAsistenciaYCuestionario(
                usuarioId = estudianteId,
                claseId = claseId,
                esPresente = true,
                respuestasJson = null
            )
            val remoteEventoId = repository.obtenerClasePorId(claseId)?.remoteEventoId
            val detalleUbicacion = if (remoteEventoId != null) {
                _ubicacionesEnCurso.update { it + 1 }
                try {
                    registrarAsistenciaEventoRemoto(remoteEventoId, estudianteId, syncRepository, ubicacionRepository)
                } finally {
                    _ubicacionesEnCurso.update { it - 1 }
                }
            } else {
                null
            }
            onSuccess(detalleUbicacion)
        }
    }

    fun obtenerUbicacion(onObtenida: (Double, Double) -> Unit) {
        viewModelScope.launch {
            when (val resultado = ubicacionRepository.obtenerUbicacionActual()) {
                is ResultadoUbicacion.Obtenida -> {
                    onObtenida(resultado.coordenada.latitud, resultado.coordenada.longitud)
                }
                else -> {}
            }
        }
    }

    fun crearClase(
        nombre: String,
        descripcion: String,
        cuestionarioJson: String,
        estado: String,
        remoteEventoId: Long? = null,
        recinto: String? = null,
        direccion: String? = null,
        latitud: Double? = null,
        longitud: Double? = null,
        radioMetros: Int? = null
    ) {
        viewModelScope.launch {
            val nuevaClase = ClaseEntity(
                nombre = nombre,
                descripcion = descripcion,
                profesorId = profesorId,
                cuestionarioEstructuraJson = cuestionarioJson,
                estado = estado,
                remoteEventoId = remoteEventoId,
                recinto = recinto,
                direccion = direccion,
                latitud = latitud,
                longitud = longitud,
                radioMetros = radioMetros
            )
            repository.crearClase(nuevaClase)
        }
    }
}
