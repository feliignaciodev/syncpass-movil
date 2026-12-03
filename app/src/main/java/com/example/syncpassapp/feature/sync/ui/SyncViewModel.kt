package com.example.syncpassapp.feature.sync.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.syncpassapp.core.common.location.ResultadoUbicacion
import com.example.syncpassapp.core.common.location.ValidacionUbicacion
import com.example.syncpassapp.core.common.location.coordenada
import com.example.syncpassapp.core.database.local.entities.EventoEntity
import com.example.syncpassapp.core.database.local.entities.ParticipanteEntity
import com.example.syncpassapp.core.database.repository.SyncRepository
import com.example.syncpassapp.core.database.repository.UbicacionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado de sincronización esperado por [com.example.syncpassapp.feature.perfil.ui.ProfileScreen].
 * Se mantiene esta forma para no romper la integración ya existente en la UI.
 */
data class SyncUiState(
    val pendientesAsistencias: Int = 0,
    val pendientesEncuestas: Int = 0,
    val sincronizando: Boolean = false,
    val isDownloading: Boolean = false,
    val mensaje: String? = null,
    val esError: Boolean = false,
    val aceptados: Int = 0,
    val duplicados: Int = 0,
    val rechazados: Int = 0,
    val eventos: List<EventoEntity> = emptyList(),
    val participantes: List<ParticipanteEntity> = emptyList(),
    /** true mientras se espera el fix para el registro offline (máx. ~15 s). */
    val obteniendoUbicacion: Boolean = false,
    /** Última ubicación pedida para el registro offline; null si aún no se pidió. */
    val ubicacion: ResultadoUbicacion? = null
) {
    val totalPendientes: Int get() = pendientesAsistencias + pendientesEncuestas
}

@HiltViewModel
class SyncViewModel @Inject constructor(
    private val syncRepository: SyncRepository,
    private val ubicacionRepository: UbicacionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SyncUiState())
    val uiState: StateFlow<SyncUiState> = _uiState.asStateFlow()

    private var pedidoUbicacion: Job? = null

    init {
        viewModelScope.launch {
            syncRepository.asistenciasPendientes.collectLatest { count ->
                _uiState.value = _uiState.value.copy(pendientesAsistencias = count)
            }
        }
        viewModelScope.launch {
            syncRepository.encuestasPendientes.collectLatest { count ->
                _uiState.value = _uiState.value.copy(pendientesEncuestas = count)
            }
        }
        viewModelScope.launch {
            syncRepository.obtenerEventosLocales().collectLatest { lista ->
                _uiState.value = _uiState.value.copy(eventos = lista)
            }
        }
        viewModelScope.launch {
            syncRepository.obtenerParticipantesLocales().collectLatest { lista ->
                _uiState.value = _uiState.value.copy(participantes = lista)
            }
        }
    }

    fun descargarCatalogo() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDownloading = true, mensaje = null, esError = false)
            val result = syncRepository.descargarYGuardarCatalogo()
            _uiState.value = if (result.isSuccess) {
                _uiState.value.copy(isDownloading = false, mensaje = "Catálogo descargado correctamente.")
            } else {
                _uiState.value.copy(
                    isDownloading = false,
                    mensaje = result.exceptionOrNull()?.message ?: "No se pudo descargar el catálogo.",
                    esError = true
                )
            }
        }
    }

    fun sincronizarPendientes() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(sincronizando = true, mensaje = null, esError = false)
            val result = syncRepository.sincronizarPendientes()
            _uiState.value = if (result.isSuccess) {
                val resumen = result.getOrNull()
                if (resumen == null) {
                    _uiState.value.copy(sincronizando = false, mensaje = "No hay registros pendientes.")
                } else {
                    _uiState.value.copy(
                        sincronizando = false,
                        mensaje = "Sincronización completada.",
                        esError = false,
                        aceptados = resumen.aceptados,
                        duplicados = resumen.duplicados,
                        rechazados = resumen.rechazados
                    )
                }
            } else {
                _uiState.value.copy(
                    sincronizando = false,
                    mensaje = result.exceptionOrNull()?.message?.let {
                        "$it. Los registros pendientes se conservan."
                    } ?: "Error de red. Los registros pendientes se conservan.",
                    esError = true
                )
            }
        }
    }

    /**
     * Pide la ubicación real del teléfono para el registro offline. La UI la llama después de
     * resolver el permiso de ubicación: si se denegó, el resultado es SinPermiso y la asistencia
     * se guardará como SIN_UBICACION. Un pedido nuevo (Reintentar) cancela el anterior.
     */
    fun obtenerUbicacion() {
        pedidoUbicacion?.cancel()
        _uiState.update { it.copy(obteniendoUbicacion = true, ubicacion = null) }
        pedidoUbicacion = viewModelScope.launch {
            val resultado = ubicacionRepository.obtenerUbicacionActual()
            _uiState.update { it.copy(obteniendoUbicacion = false, ubicacion = resultado) }
        }
    }

    /**
     * Registra una asistencia pendiente usando IDs del catálogo remoto.
     * No modifica el flujo de clases existente: es una captura adicional que
     * demuestra el ciclo offline -> pendiente -> sync sin inventar IDs.
     *
     * Usa la última ubicación obtenida con [obtenerUbicacion] (la misma que muestra el
     * diálogo); sin ella el registro queda SIN_UBICACION.
     */
    fun registrarAsistenciaOffline(
        eventoId: Long,
        participanteId: String,
        tipoParticipante: String,
        inscritoEnSitio: Boolean = false,
        registradoPor: Long? = null,
        dispositivoId: String? = null
    ) {
        viewModelScope.launch {
            val ubicacion = _uiState.value.ubicacion
            val validacion = syncRepository.registrarAsistenciaPendiente(
                eventoId = eventoId,
                participanteId = participanteId,
                tipoParticipante = tipoParticipante,
                coordenada = ubicacion?.coordenada,
                inscritoEnSitio = inscritoEnSitio,
                registradoPor = registradoPor,
                dispositivoId = dispositivoId
            )
            _uiState.update {
                it.copy(
                    mensaje = "Asistencia guardada como pendiente. Ubicación: " +
                        ValidacionUbicacion.describir(validacion, ubicacion) + ".",
                    esError = false
                )
            }
        }
    }

    /**
     * Reporta al backend la ubicación actual del alumno para un evento (vigencia de 5 minutos),
     * para que pueda acreditar asistencia dentro del área configurada. Requiere conexión.
     */
    fun reportarUbicacionAlumno(eventoId: Long, participanteId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(obteniendoUbicacion = true, mensaje = null, esError = false) }
            val ubicacion = ubicacionRepository.obtenerUbicacionActual()
            val coordenada = ubicacion.coordenada
            if (coordenada == null) {
                _uiState.update {
                    it.copy(
                        obteniendoUbicacion = false,
                        mensaje = "No se pudo obtener tu ubicación. Activa el GPS y concede el permiso.",
                        esError = true
                    )
                }
                return@launch
            }
            val resultado = syncRepository.reportarUbicacionAlumno(eventoId, participanteId, coordenada)
            _uiState.update { estado ->
                if (resultado.isSuccess) {
                    estado.copy(
                        obteniendoUbicacion = false,
                        mensaje = "Ubicación reportada. Tienes 5 minutos para registrar la asistencia dentro del área.",
                        esError = false
                    )
                } else {
                    estado.copy(
                        obteniendoUbicacion = false,
                        mensaje = "No se pudo reportar la ubicación: " +
                            (resultado.exceptionOrNull()?.message ?: "revisa la conexión") + ".",
                        esError = true
                    )
                }
            }
        }
    }

    fun limpiarMensaje() {
        _uiState.value = _uiState.value.copy(mensaje = null, esError = false)
    }
}
