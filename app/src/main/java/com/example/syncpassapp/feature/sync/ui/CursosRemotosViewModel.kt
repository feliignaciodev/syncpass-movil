package com.example.syncpassapp.feature.sync.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.syncpassapp.core.common.location.ResultadoUbicacion
import com.example.syncpassapp.core.database.local.entities.EventoEntity
import com.example.syncpassapp.core.database.local.entities.ProyectoEntity
import com.example.syncpassapp.core.database.repository.CursoRepository
import com.example.syncpassapp.core.database.repository.SyncRepository
import com.example.syncpassapp.core.database.repository.UbicacionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Expone los cursos (proyectos) descargados del backend, permite refrescarlos y crear uno con evento y ubicación.
 */
@HiltViewModel
class CursosRemotosViewModel @Inject constructor(
    private val syncRepository: SyncRepository,
    private val cursoRepository: CursoRepository,
    private val ubicacionRepository: UbicacionRepository
) : ViewModel() {

    val cursos: StateFlow<List<ProyectoEntity>> = syncRepository.obtenerCursosRemotos()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val eventos: StateFlow<List<EventoEntity>> = syncRepository.obtenerEventosLocales()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _descargando = MutableStateFlow(false)
    val descargando: StateFlow<Boolean> = _descargando

    private val _creando = MutableStateFlow(false)
    val creando: StateFlow<Boolean> = _creando

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje

    fun descargar() {
        viewModelScope.launch {
            _descargando.value = true
            _mensaje.value = null
            val result = syncRepository.descargarYGuardarCatalogo()
            _descargando.value = false
            _mensaje.value = if (result.isSuccess) {
                "Cursos actualizados desde el servidor."
            } else {
                result.exceptionOrNull()?.message ?: "No se pudieron descargar los cursos."
            }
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

    fun crearCurso(
        titulo: String,
        descripcion: String?,
        areaTematica: String,
        unidadVecinal: String,
        fechaInicio: String,
        fechaTermino: String,
        estado: String = "PLANIFICADO",
        eventoNombre: String,
        cuposMaximos: Int = 100,
        quorumMinimo: Int = 10,
        recinto: String,
        direccion: String,
        latitud: Double,
        longitud: Double,
        radioMetros: Int = 100
    ) {
        viewModelScope.launch {
            _creando.value = true
            _mensaje.value = null
            val resultado = cursoRepository.crearCurso(
                titulo = titulo,
                descripcion = descripcion,
                areaTematica = areaTematica,
                unidadVecinal = unidadVecinal,
                fechaInicio = fechaInicio,
                fechaTermino = fechaTermino,
                estado = estado,
                eventoNombre = eventoNombre,
                fechaHora = System.currentTimeMillis(),
                cuposMaximos = cuposMaximos,
                quorumMinimo = quorumMinimo,
                recinto = recinto,
                direccion = direccion,
                latitud = latitud,
                longitud = longitud,
                radioMetros = radioMetros
            )
            if (resultado.isSuccess) {
                _mensaje.value = "Curso creado exitosamente."
                syncRepository.descargarYGuardarCatalogo()
            } else {
                _mensaje.value = resultado.exceptionOrNull()?.message ?: "No se pudo crear el curso."
            }
            _creando.value = false
        }
    }

    fun limpiarMensaje() {
        _mensaje.value = null
    }
}
